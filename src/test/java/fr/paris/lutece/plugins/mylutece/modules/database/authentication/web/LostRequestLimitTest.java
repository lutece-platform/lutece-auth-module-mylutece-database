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

import java.util.Random;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUser;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUserHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.key.DatabaseUserKey;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.key.DatabaseUserKeyHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabasePlugin;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabaseService;
import fr.paris.lutece.portal.service.mail.MailService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * The lost password and lost login pages send a limited number of mails per e-mail and per client address (3 and 10 within 60 minutes by
 * default), with the usual answer beyond the limit
 */
public class LostRequestLimitTest extends LuteceTestCase
{
    private static final String PROPERTY_BASE_URL = "lutece.base.url";
    private static final String BASE_URL = "http://localhost/lutece";
    private static final String PASSWORD = "Junit-Passw0rd!";
    private static final Random RANDOM = new Random( );

    @Inject
    private MyLuteceDatabaseApp _app;

    @Inject
    private DatabaseService _databaseService;

    private Plugin _plugin;
    private DatabaseUser _user;
    private String _strLogin;
    private String _strEmail;
    private String _strIp;

    @BeforeEach
    public void createUser( )
    {
        // The mails carry a link with a key: they are sent only when a trusted base url is configured (LUT-36339)
        System.setProperty( PROPERTY_BASE_URL, BASE_URL );
        _plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        _strLogin = "junit" + UUID.randomUUID( ).toString( ).replace( "-", "" ).substring( 0, 12 );
        _strEmail = _strLogin + "@junit.fr";
        // Each test comes from its own client address, so that the tests do not count each other's requests
        _strIp = "10." + RANDOM.nextInt( 256 ) + "." + RANDOM.nextInt( 256 ) + "." + ( 1 + RANDOM.nextInt( 254 ) );
        _user = new DatabaseUser( );
        _user.setLogin( _strLogin );
        _user.setFirstName( _strLogin );
        _user.setLastName( _strLogin );
        _user.setEmail( _strEmail );
        _user.setStatus( DatabaseUser.STATUS_ACTIVATED );
        _databaseService.doCreateUser( _user, PASSWORD, _plugin );
    }

    @AfterEach
    public void removeUser( )
    {
        System.clearProperty( PROPERTY_BASE_URL );
        DatabaseUserKeyHome.removeByIdUser( _user.getUserId( ) );
        DatabaseUserHome.remove( _user, _plugin );
    }

    private MockHttpServletRequest newRequest( String strEmail, String strIp )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setRemoteAddr( strIp );
        request.addParameter( "plugin_name", DatabasePlugin.PLUGIN_NAME );
        request.addParameter( "email", strEmail );

        return request;
    }

    private String sendPassword( String strEmail, String strIp )
    {
        return _app.doSendPassword( newRequest( strEmail, strIp ) );
    }

    private String sendLogin( String strEmail, String strIp )
    {
        return _app.doSendLogin( newRequest( strEmail, strIp ) );
    }

    private String currentKey( )
    {
        DatabaseUserKey key = DatabaseUserKeyHome.findKeyByLogin( _strLogin );

        return ( key == null ) ? null : key.getKey( );
    }

    @Test
    public void testTheMailsOfAnEmailAreLimited( )
    {
        int nQueueBefore = MailService.getQueue( ).size( );
        String strFirstUrl = null;
        for ( int i = 0; i < 3; i++ )
        {
            String strUrl = sendPassword( _strEmail, _strIp );
            strFirstUrl = ( strFirstUrl == null ) ? strUrl : strFirstUrl;
            assertEquals( strFirstUrl, strUrl );
        }
        String strKeyOfTheLastMail = currentKey( );
        assertNotNull( strKeyOfTheLastMail );

        for ( int i = 0; i < 17; i++ )
        {
            assertEquals( strFirstUrl, sendPassword( _strEmail, _strIp ), "beyond the limit the answer stays the same" );
        }

        assertEquals( strKeyOfTheLastMail, currentKey( ), "beyond the limit no new mail (and no new key) is made" );
        assertTrue( MailService.getQueue( ).size( ) - nQueueBefore <= 3, "at most 3 mails queued for 20 requests" );
    }

    @Test
    public void testTheLimitOfAnEmailHoldsFromAnyClientAddress( )
    {
        for ( int i = 0; i < 3; i++ )
        {
            sendPassword( _strEmail, _strIp + i );
        }
        String strKeyOfTheLastMail = currentKey( );

        sendPassword( _strEmail, "192.168." + RANDOM.nextInt( 256 ) + ".1" );

        assertEquals( strKeyOfTheLastMail, currentKey( ), "the limit of an e-mail does not depend on the client address" );
    }

    @Test
    public void testTheMailsOfAClientAddressAreLimited( )
    {
        for ( int i = 0; i < 10; i++ )
        {
            String strUrl = sendPassword( "unknown-" + i + "-" + _strEmail, _strIp );
            assertFalse( strUrl.contains( "error_code" ), strUrl );
        }

        String strUrl = sendPassword( _strEmail, _strIp );

        assertFalse( strUrl.contains( "error_code" ), "the usual answer beyond the limit: " + strUrl );
        assertNull( currentKey( ), "beyond the limit of the client address no mail is made" );
    }

    @Test
    public void testLostLoginAndLostPasswordShareTheLimit( )
    {
        for ( int i = 0; i < 3; i++ )
        {
            String strUrl = sendLogin( _strEmail, _strIp );
            assertFalse( strUrl.contains( "error_code" ), strUrl );
        }

        sendPassword( _strEmail, _strIp );

        assertNull( currentKey( ), "the lost login requests count for the lost password page too" );
    }
}
