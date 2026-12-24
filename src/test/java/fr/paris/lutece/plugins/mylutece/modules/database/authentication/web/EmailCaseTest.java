/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.mylutece.modules.database.authentication.web;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUser;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUserHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.LoginCaseEmulation;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.key.DatabaseUserKeyHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabasePlugin;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabaseService;
import fr.paris.lutece.portal.service.mail.MailItem;
import fr.paris.lutece.portal.service.mail.MailService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * The e-mails compared without case, as the databases of the sites do (collation lutece_ci on PostgreSQL, _ci collations on MariaDB/MySQL),
 * emulated on HSQLDB with the type VARCHAR_IGNORECASE: the lost password and lost login pages find every user of an e-mail whatever the case
 * typed, several users sharing it, and send each mail to the stored e-mail of the account.
 */
public class EmailCaseTest extends LuteceTestCase
{
    private static final String PROPERTY_BASE_URL = "lutece.base.url";
    private static final String BASE_URL = "http://localhost/lutece";
    private static final String PASSWORD = "Junit-Passw0rd!";
    private static final String SQL_ALTER_EMAIL = "ALTER TABLE mylutece_database_user ALTER COLUMN email ";
    private static final Random RANDOM = new Random( );

    @Inject
    private MyLuteceDatabaseApp _app;

    @Inject
    private DatabaseService _databaseService;

    private Plugin _plugin;
    private DatabaseUser _first;
    private DatabaseUser _second;
    private String _strName;

    private DatabaseUser createUser( String strLogin, String strEmail )
    {
        DatabaseUser user = new DatabaseUser( );
        user.setLogin( strLogin );
        user.setFirstName( strLogin );
        user.setLastName( strLogin );
        user.setEmail( strEmail );
        user.setStatus( DatabaseUser.STATUS_ACTIVATED );
        _databaseService.doCreateUser( user, PASSWORD, _plugin );

        return user;
    }

    @BeforeEach
    public void createUsers( )
    {
        // The mails carry a link with a key: they are sent only when a trusted base url is configured (LUT-36339)
        System.setProperty( PROPERTY_BASE_URL, BASE_URL );
        _plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        LoginCaseEmulation.execute( SQL_ALTER_EMAIL + "VARCHAR_IGNORECASE(100)", _plugin );
        _strName = "junit" + UUID.randomUUID( ).toString( ).replace( "-", "" ).substring( 0, 12 );
        // two accounts of one e-mail, stored with different cases
        _first = createUser( _strName + "a", _strName + "@Junit.fr" );
        _second = createUser( _strName + "b", _strName + "@junit.fr" );
    }

    @AfterEach
    public void removeUsers( )
    {
        System.clearProperty( PROPERTY_BASE_URL );
        for ( DatabaseUser user : new DatabaseUser [ ] {
                _first, _second
        } )
        {
            DatabaseUserKeyHome.removeByIdUser( user.getUserId( ) );
            DatabaseUserHome.remove( user, _plugin );
        }
        LoginCaseEmulation.execute( SQL_ALTER_EMAIL + "VARCHAR(100)", _plugin );
    }

    private MockHttpServletRequest newRequest( String strEmail )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        // its own client address, so that the limit of the requests of a client does not depend on the other tests
        request.setRemoteAddr( "10." + RANDOM.nextInt( 256 ) + "." + RANDOM.nextInt( 256 ) + "." + ( 1 + RANDOM.nextInt( 254 ) ) );
        request.addParameter( "plugin_name", DatabasePlugin.PLUGIN_NAME );
        request.addParameter( "email", strEmail );

        return request;
    }

    private static void emptyQueue( )
    {
        while ( MailService.getQueue( ).size( ) > 0 )
        {
            MailService.getQueue( ).consume( );
        }
    }

    private static Set<String> queuedRecipients( )
    {
        Set<String> setRecipients = new HashSet<>( );

        while ( MailService.getQueue( ).size( ) > 0 )
        {
            MailItem item = MailService.getQueue( ).consume( );
            setRecipients.add( item.getRecipientsTo( ) );
        }

        return setRecipients;
    }

    @Test
    public void testLostPasswordFindsEveryUserOfTheEmailWhateverItsCase( )
    {
        emptyQueue( );
        String strUrl = _app.doSendPassword( newRequest( _strName.toUpperCase( ) + "@JUNIT.FR" ) );

        assertFalse( strUrl.contains( "error_code" ), strUrl );
        assertNotNull( DatabaseUserKeyHome.findKeyByLogin( _first.getLogin( ) ), "a reinit key for the first account" );
        assertNotNull( DatabaseUserKeyHome.findKeyByLogin( _second.getLogin( ) ), "a reinit key for the second account" );
        assertEquals( Set.of( _first.getEmail( ), _second.getEmail( ) ), queuedRecipients( ), "each mail goes to the stored e-mail of its account" );
    }

    @Test
    public void testLostLoginFindsEveryUserOfTheEmailWhateverItsCase( )
    {
        emptyQueue( );
        String strUrl = _app.doSendLogin( newRequest( _strName.toUpperCase( ) + "@JUNIT.FR" ) );

        assertFalse( strUrl.contains( "error_code" ), strUrl );
        assertEquals( Set.of( _first.getEmail( ), _second.getEmail( ) ), queuedRecipients( ), "each mail goes to the stored e-mail of its account" );
    }

    @Test
    public void testFindUsersOfAnEmail( )
    {
        assertEquals( 2, DatabaseUserHome.findDatabaseUsersListForEmail( _strName + "@JUNIT.fr", _plugin ).size( ) );
    }
}
