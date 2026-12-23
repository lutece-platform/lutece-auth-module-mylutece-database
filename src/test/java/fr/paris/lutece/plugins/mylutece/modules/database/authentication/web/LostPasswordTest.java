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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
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
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.portal.service.template.DatabaseTemplateService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.sql.DAOUtil;
import jakarta.inject.Inject;

/**
 * The lost password page sends only a reset link: it does not reveal the accounts and does not change the password of the account
 */
public class LostPasswordTest extends LuteceTestCase
{
    private static final String PROPERTY_BASE_URL = "lutece.base.url";
    private static final String BASE_URL = "http://localhost/lutece";
    private static final String PASSWORD = "Junit-Passw0rd!";
    private static final String TEMPLATE_KEY = "mylutece_database_mailLostPassword";
    private static final String UPGRADE_SCRIPT = "src/sql/plugins/mylutece/modules/database/upgrade/update_db_mylutece_database-7.0.0-7.1.0.sql";
    private static final String UPGRADE_CHANGESET = "-- changeset mylutece-database:update_db_mylutece_database-7.0.0-7.1.0.sql-rev2.sql";
    private static final String UUID_V4 = "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}";

    @Inject
    private MyLuteceDatabaseApp _app;

    @Inject
    private DatabaseService _databaseService;

    private Plugin _plugin;
    private DatabaseUser _user;
    private String _strLogin;
    private String _strOriginalTemplate;

    @BeforeEach
    public void createUser( )
    {
        // The mails carry a link with a key: they are sent only when a trusted base url is configured (LUT-36339)
        System.setProperty( PROPERTY_BASE_URL, BASE_URL );
        _plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        _strOriginalTemplate = DatabaseTemplateService.getTemplateFromKey( TEMPLATE_KEY );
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
        System.clearProperty( PROPERTY_BASE_URL );
        DatabaseTemplateService.updateTemplate( TEMPLATE_KEY, _strOriginalTemplate );
        DatabaseUserKeyHome.removeByIdUser( _user.getUserId( ) );
        DatabaseUserHome.remove( _user, _plugin );
    }

    private String sendPassword( String strEmail )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "plugin_name", DatabasePlugin.PLUGIN_NAME );
        request.addParameter( "email", strEmail );

        return _app.doSendPassword( request );
    }

    @Test
    public void testLostPasswordKeepsThePasswordAndDoesNotRevealTheAccount( )
    {
        String strKnownUrl = sendPassword( _strLogin + "@junit.fr" );
        String strUnknownUrl = sendPassword( "unknown-" + _strLogin + "@junit.fr" );

        assertTrue( "asking for a lost password must not change the password before the link of the e-mail is used",
                _databaseService.checkPassword( _strLogin, PASSWORD, _plugin ) );
        assertNotNull( "the mail of a known e-mail carries a reinit link", DatabaseUserKeyHome.findKeyByLogin( _strLogin ) );
        assertFalse( "known e-mail: " + strKnownUrl, strKnownUrl.contains( "error_code" ) );
        assertFalse( "the answer for an unknown e-mail must not differ: " + strUnknownUrl, strUnknownUrl.contains( "error_code" ) );
        assertEquals( strKnownUrl.replace( _strLogin + "@", "X@" ), strUnknownUrl.replace( "unknown-" + _strLogin + "@", "X@" ),
                "same answer for a known and an unknown e-mail" );
    }

    @Test
    public void testEachRequestGetsAFreshKeyAndRemovesTheFormerOne( )
    {
        sendPassword( _strLogin + "@junit.fr" );
        DatabaseUserKey firstKey = DatabaseUserKeyHome.findKeyByLogin( _strLogin );
        sendPassword( _strLogin + "@junit.fr" );
        DatabaseUserKey secondKey = DatabaseUserKeyHome.findKeyByLogin( _strLogin );

        assertNotNull( firstKey );
        assertNotNull( secondKey );
        assertFalse( "a new request gets a new key", firstKey.getKey( ).equals( secondKey.getKey( ) ) );
        assertNull( DatabaseUserKeyHome.findByPrimaryKey( firstKey.getKey( ) ), "the key of the former mail is removed" );
        assertTrue( "the key is a random (SecureRandom) UUID: " + secondKey.getKey( ), secondKey.getKey( ).matches( UUID_V4 ) );
    }

    @Test
    public void testTheKeyIsRemovedOnceUsed( )
    {
        sendPassword( _strLogin + "@junit.fr" );
        DatabaseUserKey key = DatabaseUserKeyHome.findKeyByLogin( _strLogin );
        assertNotNull( key );

        String strNewPassword = PASSWORD + "-new1";
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "plugin_name", DatabasePlugin.PLUGIN_NAME );
        request.addParameter( "key", key.getKey( ) );
        request.addParameter( "password", strNewPassword );
        request.addParameter( "confirmation_password", strNewPassword );
        String strUrl = _app.doReinitPassword( request );

        assertTrue( strUrl, strUrl.contains( "success_url" ) );
        assertTrue( _databaseService.checkPassword( _strLogin, strNewPassword, _plugin ) );
        assertNull( DatabaseUserKeyHome.findByPrimaryKey( key.getKey( ) ), "a used key is removed" );
    }

    @Test
    public void testCustomizedTemplateWithTheFormerNewPassword( )
    {
        String strCustomized = "<p>Mot de passe : ${new_password}</p><p><a href=\"${reinit_url}\">lien</a></p>";

        // FreeMarker raises on the placeholder when the model does not provide it
        HashMap<String, Object> model = new HashMap<>( );
        model.put( "reinit_url", "http://junit/reinit" );
        assertThrows( Exception.class, ( ) -> AppTemplateService.getTemplateFromStringFtl( strCustomized, Locale.FRENCH, model ).getHtml( ) );

        // The lost password page gives the placeholder an empty value: the mail of a customized template is still built and queued
        DatabaseTemplateService.updateTemplate( TEMPLATE_KEY, strCustomized );
        assertEquals( strCustomized, DatabaseTemplateService.getTemplateFromKey( TEMPLATE_KEY ) );
        String strUrl = sendPassword( _strLogin + "@junit.fr" );
        assertFalse( strUrl, strUrl.contains( "error_code" ) );
        assertNotNull( "the mail is built and its key created", DatabaseUserKeyHome.findKeyByLogin( _strLogin ) );
    }

    @Test
    public void testUpgradeRemovesThePlaceholderFromEveryTemplate( ) throws Exception
    {
        String strDefault = "<html><head><title>#i18n{mylutece.email_reinit.object}</title></head><body><p>#i18n{mylutece.email_reinit.content.text}<br /></p>"
                + "<p>#i18n{mylutece.email_reinit.content.newPassword} : ${new_password}<br /></p></body></html>"
                + "<p>#i18n{mylutece.email_reinit.content.reinitPassword}<a href=\"${reinit_url}\">#i18n{mylutece.email_reinit.content.labelLink}</a></p>";
        String strCustomized = "<p>Votre mot de passe : <b>${new_password}</b> ou ${new_password!}</p><a href=\"${reinit_url}\">ici</a>";

        for ( String strTemplate : new String [ ] {
                strDefault, strCustomized
        } )
        {
            DatabaseTemplateService.updateTemplate( TEMPLATE_KEY, strTemplate );
            runUpgradeChangeset( );
            String strUpgraded = DatabaseTemplateService.getTemplateFromKey( TEMPLATE_KEY );
            assertFalse( "placeholder left in " + strUpgraded, strUpgraded.contains( "new_password" ) );
            assertTrue( strUpgraded, strUpgraded.contains( "${reinit_url}" ) );
            // The upgraded template renders with the model of the lost password page minus the former new password
            HashMap<String, Object> model = new HashMap<>( );
            model.put( "reinit_url", "http://junit/reinit" );
            assertTrue( AppTemplateService.getTemplateFromStringFtl( strUpgraded, Locale.FRENCH, model ).getHtml( ).contains( "http://junit/reinit" ) );
        }
        assertTrue( "the default mail now uses the text of the module",
                runUpgradeOn( strDefault ).contains( "#i18n{module.mylutece.database.email.lost_password.text}" ) );
    }

    private String runUpgradeOn( String strTemplate ) throws Exception
    {
        DatabaseTemplateService.updateTemplate( TEMPLATE_KEY, strTemplate );
        runUpgradeChangeset( );

        return DatabaseTemplateService.getTemplateFromKey( TEMPLATE_KEY );
    }

    /**
     * Runs the core_template statements of the upgrade changeset, as written in the script
     */
    private void runUpgradeChangeset( ) throws Exception
    {
        String strScript = new String( Files.readAllBytes( Paths.get( UPGRADE_SCRIPT ) ), StandardCharsets.UTF_8 );
        int nStart = strScript.indexOf( UPGRADE_CHANGESET );
        assertTrue( "changeset not found", nStart >= 0 );
        int nCount = 0;
        for ( String strLine : strScript.substring( nStart ).split( "\\r?\\n" ) )
        {
            if ( strLine.startsWith( "UPDATE core_template" ) )
            {
                try ( DAOUtil daoUtil = new DAOUtil( strLine.substring( 0, strLine.lastIndexOf( ';' ) ) ) )
                {
                    daoUtil.executeUpdate( );
                }
                nCount++;
            }
        }
        assertEquals( 4, nCount, "statements of the changeset on core_template" );
    }
}
