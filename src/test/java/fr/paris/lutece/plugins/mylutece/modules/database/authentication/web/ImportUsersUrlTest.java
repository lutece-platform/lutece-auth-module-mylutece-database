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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.jboss.weld.proxy.WeldClientProxy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUser;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUserHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabasePlugin;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabaseResourceIdService;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.ImportDatabaseUserService;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.rbac.RBACHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.mail.MailItem;
import fr.paris.lutece.portal.service.mail.MailService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.upload.MultipartItem;
import fr.paris.lutece.portal.service.upload.TemporaryFileMultipartItem;
import fr.paris.lutece.portal.util.mvc.admin.MVCAdminJspBean;
import fr.paris.lutece.portal.web.upload.MultipartHttpServletRequest;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import fr.paris.lutece.test.mocks.mail.MockMailbox;
import jakarta.inject.Inject;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;

/**
 * The link of the site in the mail sent to an imported user
 */
public class ImportUsersUrlTest extends LuteceTestCase
{
    private static final String PROPERTY_ALLOWED_HOSTS = "lutece.security.allowedHosts";
    private static final String PROPERTY_PROD_URL = "lutece.prod.url";
    private static final String PROD_URL = "https://prod.example.test/site";
    private static final String LISTED_HOST = "www.example.test";
    private static final String OTHER_HOST = "other.example.test";
    private static final String ROLE = "database_import_url_test";

    @Inject
    private DatabaseJspBean _bean;

    private Plugin _plugin;
    private int _nIdRbac;
    private String _strLogin;

    @BeforeEach
    public void createRight( )
    {
        clearUrls( );
        _plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        RBAC rbac = new RBAC( );
        rbac.setRoleKey( ROLE );
        rbac.setResourceTypeKey( DatabaseResourceIdService.RESOURCE_TYPE );
        rbac.setResourceId( RBAC.WILDCARD_RESOURCES_ID );
        rbac.setPermissionKey( RBAC.WILDCARD_PERMISSIONS_KEY );
        _nIdRbac = RBACHome.create( rbac ).getRBACId( );
    }

    @AfterEach
    public void removeRight( )
    {
        clearUrls( );
        RBACHome.remove( _nIdRbac );
        removeUser( );
    }

    /**
     * The url of the configuration, whatever the host of the request, or the one of a listed host
     */
    @Test
    public void testImportWithTheUrlOfTheSite( ) throws Exception
    {
        System.setProperty( PROPERTY_PROD_URL, PROD_URL );
        String strMail = importUser( OTHER_HOST );
        assertTrue( strMail.contains( PROD_URL + "/jsp/site/Portal.jsp" ), strMail );
        assertFalse( strMail.contains( OTHER_HOST ), strMail );

        System.clearProperty( PROPERTY_PROD_URL );
        System.setProperty( PROPERTY_ALLOWED_HOSTS, LISTED_HOST );
        strMail = importUser( LISTED_HOST );
        assertTrue( strMail.contains( "http://" + LISTED_HOST ), strMail );
    }

    /**
     * The url of the site is not known: the mail is sent, with the login and without link
     */
    @Test
    public void testImportWithoutTheUrlOfTheSite( ) throws Exception
    {
        System.setProperty( PROPERTY_ALLOWED_HOSTS, LISTED_HOST );
        String strMail = importUser( OTHER_HOST );
        assertFalse( strMail.contains( OTHER_HOST ), strMail );
        assertFalse( strMail.contains( "href=" ), strMail );
    }

    private String importUser( String strHost ) throws Exception
    {
        removeUser( );
        _strLogin = "import" + System.nanoTime( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setServerName( strHost );
        request.addHeader( "Host", strHost );

        AdminUser user = new AdminUser( );
        user.setRoles( Map.of( ROLE, new RBACRole( ROLE, ROLE ) ) );
        AdminUserUtils.registerAdminUserWithRight( request, user, DatabaseJspBean.RIGHT_MANAGE_DATABASE_USERS );

        File file = File.createTempFile( "import", ".csv" );
        String strSeparator = String.valueOf( new ImportDatabaseUserService( ).getCSVSeparator( ) );
        Files.writeString( file.toPath( ), String.join( strSeparator, _strLogin, "Last", "First", _strLogin + "@example.org", "1", "", "" ) + "\n",
                StandardCharsets.UTF_8 );
        MultipartItem item = new TemporaryFileMultipartItem( file, "import.csv", "text/csv", "import_file" );
        MultipartHttpServletRequest multipartRequest = new MultipartHttpServletRequest( request, Map.of( "import_file", List.of( item ) ), Map.of( ) );

        _bean.init( multipartRequest, DatabaseJspBean.RIGHT_MANAGE_DATABASE_USERS );
        Field field = MVCAdminJspBean.class.getDeclaredField( "_response" );
        field.setAccessible( true );
        field.set( ( (WeldClientProxy) _bean ).getMetadata( ).getContextualInstance( ), new MockHttpServletResponse( ) );
        _bean.doImportUsersFromFile( multipartRequest );

        return readMail( _strLogin );
    }

    private void removeUser( )
    {
        if ( _strLogin != null )
        {
            int nIdUser = DatabaseUserHome.findDatabaseUserIdFromLogin( _strLogin, _plugin );
            DatabaseUser user = DatabaseUserHome.findByPrimaryKey( nIdUser, _plugin );

            if ( user != null )
            {
                DatabaseUserHome.remove( user, _plugin );
            }
        }
    }

    /**
     * The mail of the test. The mail daemon, signaled when a mail is queued, may already have sent it to the test mailbox: both the queue and the
     * mailbox are read
     */
    private String readMail( String strMarker ) throws MessagingException, IOException, InterruptedException
    {
        long lEnd = System.nanoTime( ) + TimeUnit.SECONDS.toNanos( 30 );

        while ( System.nanoTime( ) < lEnd )
        {
            while ( MailService.getQueue( ).size( ) > 0 )
            {
                MailItem item = MailService.getQueue( ).consume( );

                if ( ( item != null ) && item.getMessage( ).contains( strMarker ) )
                {
                    return item.getMessage( );
                }
            }

            for ( MimeMessage message : MockMailbox.getMessages( ) )
            {
                String strText = getText( message );

                if ( strText.contains( strMarker ) )
                {
                    return strText;
                }
            }

            TimeUnit.MILLISECONDS.sleep( 100 );
        }

        return fail( "no mail" );
    }

    private static String getText( Part part ) throws MessagingException, IOException
    {
        Object content = part.getContent( );

        if ( content instanceof Multipart )
        {
            StringBuilder sb = new StringBuilder( );
            for ( int i = 0; i < ( (Multipart) content ).getCount( ); i++ )
            {
                sb.append( getText( ( (Multipart) content ).getBodyPart( i ) ) );
            }
            return sb.toString( );
        }

        return ( content instanceof InputStream ) ? new String( ( (InputStream) content ).readAllBytes( ), StandardCharsets.UTF_8 ) : String.valueOf( content );
    }

    private static void clearUrls( )
    {
        System.clearProperty( PROPERTY_ALLOWED_HOSTS );
        System.clearProperty( PROPERTY_PROD_URL );
    }
}
