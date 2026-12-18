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

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Timestamp;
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
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.key.DatabaseUserKeyService;
import fr.paris.lutece.portal.service.message.SiteMessageException;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.web.xpages.XPage;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * The link of the lost password mail can be used only within its validity (60 minutes by default)
 */
public class ReinitKeyValidityTest extends LuteceTestCase
{
    private static final String PASSWORD = "Junit-Passw0rd!";
    private static final long ONE_MINUTE = 60_000L;

    @Inject
    private MyLuteceDatabaseApp _app;

    @Inject
    private DatabaseService _databaseService;

    @Inject
    private DatabaseUserKeyService _userKeyService;

    private Plugin _plugin;
    private DatabaseUser _user;
    private String _strLogin;

    @BeforeEach
    public void createUser( )
    {
        _plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        _strLogin = "junit" + UUID.randomUUID( ).toString( ).replace( "-", "" ).substring( 0, 12 );
        _user = new DatabaseUser( );
        _user.setLogin( _strLogin );
        _user.setFirstName( _strLogin );
        _user.setLastName( _strLogin );
        _user.setEmail( _strLogin + "@junit.fr" );
        _user.setStatus( DatabaseUser.STATUS_ACTIVATED );
        _databaseService.doCreateUser( _user, PASSWORD, _plugin );
    }

    @AfterEach
    public void removeUser( )
    {
        DatabaseUserKeyHome.removeByIdUser( _user.getUserId( ) );
        DatabaseUserHome.remove( _user, _plugin );
    }

    /**
     * Stores a key created some minutes ago
     */
    private DatabaseUserKey createKey( int nMinutesAgo )
    {
        DatabaseUserKey key = new DatabaseUserKey( );
        key.setKey( UUID.randomUUID( ).toString( ) );
        key.setUserId( _user.getUserId( ) );
        key.setDateCreation( new Timestamp( System.currentTimeMillis( ) - ( nMinutesAgo * ONE_MINUTE ) ) );
        DatabaseUserKeyHome.create( key );

        return key;
    }

    private String reinitPassword( String strKey, String strNewPassword )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "plugin_name", DatabasePlugin.PLUGIN_NAME );
        request.addParameter( "key", strKey );
        request.addParameter( "password", strNewPassword );
        request.addParameter( "confirmation_password", strNewPassword );

        return _app.doReinitPassword( request );
    }

    private void openReinitPage( String strKey ) throws SiteMessageException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "key", strKey );
        _app.init( request, _plugin );
        _app.getReinitPasswordPage( new XPage( ), request );
    }

    @Test
    public void testTheKeyStoresItsCreationDate( )
    {
        long lBefore = System.currentTimeMillis( ) - 1000L;
        DatabaseUserKey key = _userKeyService.create( _user.getUserId( ) );
        DatabaseUserKey stored = DatabaseUserKeyHome.findByPrimaryKey( key.getKey( ) );

        assertNotNull( stored.getDateCreation( ), "the creation date of the key is stored" );
        assertTrue( stored.getDateCreation( ).getTime( ) >= lBefore, "the key is dated when it is created" );
        assertFalse( _userKeyService.isExpired( stored ) );
    }

    @Test
    public void testAnExpiredKeyDoesNotChangeThePasswordAndIsRemoved( )
    {
        DatabaseUserKey key = createKey( 61 );

        String strUrl = reinitPassword( key.getKey( ), PASSWORD + "-new1" );

        assertFalse( strUrl.contains( "success_url" ), strUrl );
        assertTrue( _databaseService.checkPassword( _strLogin, PASSWORD, _plugin ), "an expired link must not change the password" );
        assertNull( DatabaseUserKeyHome.findByPrimaryKey( key.getKey( ) ), "an expired key is removed when it is used" );
    }

    @Test
    public void testAKeyWithinItsValidityChangesThePasswordOnce( )
    {
        DatabaseUserKey key = createKey( 59 );

        String strNewPassword = PASSWORD + "-new2";
        String strUrl = reinitPassword( key.getKey( ), strNewPassword );

        assertTrue( strUrl.contains( "success_url" ), strUrl );
        assertTrue( _databaseService.checkPassword( _strLogin, strNewPassword, _plugin ) );
        assertNull( DatabaseUserKeyHome.findByPrimaryKey( key.getKey( ) ), "a used key is removed" );
    }

    @Test
    public void testTheReinitPageRefusesAnExpiredKeyLikeAnUnknownKey( ) throws SiteMessageException
    {
        DatabaseUserKey expired = createKey( 61 );
        DatabaseUserKey valid = createKey( 1 );

        SiteMessageException unknown = assertThrows( SiteMessageException.class, ( ) -> openReinitPage( "unknown-" + expired.getKey( ) ) );
        SiteMessageException refused = assertThrows( SiteMessageException.class, ( ) -> openReinitPage( expired.getKey( ) ) );
        assertEquals( String.valueOf( unknown.getMessage( ) ), String.valueOf( refused.getMessage( ) ), "same answer for an expired and an unknown key" );
        assertNull( DatabaseUserKeyHome.findByPrimaryKey( expired.getKey( ) ), "an expired key is removed when it is opened" );

        // A valid key opens the page
        openReinitPage( valid.getKey( ) );
        assertNotNull( DatabaseUserKeyHome.findByPrimaryKey( valid.getKey( ) ), "opening the page does not use the key" );
    }
}
