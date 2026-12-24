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

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.jboss.weld.proxy.WeldClientProxy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUser;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUserHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabasePlugin;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabaseService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.util.mvc.admin.MVCAdminJspBean;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.test.mocks.MockHttpServletResponse;
import jakarta.inject.Inject;

/**
 * Two creations with the same login made at the same time both pass the check of the free login; the database refuses the second one and the user
 * gets the answer of the check, not an error page. The concurrent creation is simulated by a service that creates a user with the same login just
 * before the creation asked by the screen.
 */
public class LoginRefusedByDatabaseTest extends LuteceTestCase
{
    private static final String PASSWORD = "Junit-Passw0rd!";
    private static final String MESSAGE_USER_EXIST = "module.mylutece.database.message.user_exist";

    @Inject
    private MyLuteceDatabaseApp _app;
    @Inject
    private DatabaseJspBean _databaseJspBean;
    @Inject
    private DatabaseService _databaseService;
    private Plugin _plugin;
    private final List<DatabaseUser> _listCreated = new ArrayList<>( );

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        super.setUp( );
        _plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
    }

    @AfterEach
    protected void tearDown( ) throws Exception
    {
        try
        {
            for ( DatabaseUser user : _listCreated )
            {
                if ( user.getUserId( ) > 0 )
                {
                    DatabaseUserHome.remove( user, _plugin );
                }
            }
            _listCreated.clear( );
        }
        finally
        {
            super.tearDown( );
        }
    }

    private static String newLogin( )
    {
        return "junit" + UUID.randomUUID( ).toString( ).replace( "-", "" );
    }

    private DatabaseUser newUser( String strLogin )
    {
        DatabaseUser user = new DatabaseUser( );
        user.setLogin( strLogin );
        user.setFirstName( "first" );
        user.setLastName( "last" );
        user.setEmail( strLogin + "@junit.fr" );
        user.setStatus( DatabaseUser.STATUS_ACTIVATED );
        return user;
    }

    /**
     * A self-registration whose login is taken at the same time gets the error of a login already used, and a single account has the login
     */
    @Test
    public void testSelfRegistration( )
    {
        String strLogin = newLogin( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "plugin_name", _plugin.getName( ) );
        request.addParameter( "login", strLogin );
        request.addParameter( "email", strLogin + "@junit.fr" );
        request.addParameter( "password", PASSWORD );
        request.addParameter( "confirmation_password", PASSWORD );
        request.addParameter( "first_name", strLogin );
        request.addParameter( "last_name", strLogin );

        String strUrl = withConcurrentCreation( _app, MyLuteceDatabaseApp.class, ( ) -> _app.doCreateAccount( request ) );

        assertTrue( strUrl.contains( "error_code=error_login_already_exists" ), strUrl );
        assertEquals( 1, DatabaseUserHome.findDatabaseUsersListForLogin( strLogin, _plugin ).size( ) );
    }

    /**
     * A user created in the back office whose login is taken at the same time gets the message of the check, which returns to the creation form
     */
    @Test
    public void testCreationInTheBackOffice( )
    {
        String strLogin = newLogin( );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "login", strLogin );
        request.addParameter( "email", strLogin + "@junit.fr" );
        request.addParameter( "first_password", PASSWORD );
        request.addParameter( "second_password", PASSWORD );
        request.addParameter( "first_name", strLogin );
        request.addParameter( "last_name", strLogin );

        RedirectResponse response = withResponse( _databaseJspBean );
        withConcurrentCreation( _databaseJspBean, DatabaseJspBean.class, ( ) -> _databaseJspBean.doCreateUser( request ) );

        assertTrue( response._strLocation.endsWith( AdminMessageService.getMessageRelativeUrl( ) ), response._strLocation );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertEquals( MESSAGE_USER_EXIST, getMessageKey( message ) );
        assertEquals( AdminMessage.TYPE_STOP, message.getType( ) );
        assertTrue( message.getBackUrl( ).endsWith( "ManageUsers.jsp?view=createUser&plugin_name=mylutece-database" ), message.getBackUrl( ) );
        assertEquals( 1, DatabaseUserHome.findDatabaseUsersListForLogin( strLogin, _plugin ).size( ) );
    }

    /**
     * A user whose login is changed in the back office to a login taken at the same time gets the message of the check and keeps its login
     */
    @Test
    public void testModificationInTheBackOffice( )
    {
        String strLogin = newLogin( );
        String strNewLogin = newLogin( );
        DatabaseUser user = newUser( strLogin );
        _databaseService.doCreateUser( user, PASSWORD, _plugin );
        _listCreated.add( user );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "mylutece_database_user_id", String.valueOf( user.getUserId( ) ) );
        request.addParameter( "login", strNewLogin );
        request.addParameter( "email", strLogin + "@junit.fr" );
        request.addParameter( "first_name", strLogin );
        request.addParameter( "last_name", strLogin );

        RedirectResponse response = withResponse( _databaseJspBean );
        withConcurrentCreation( _databaseJspBean, DatabaseJspBean.class, ( ) -> _databaseJspBean.doModifyUser( request ) );

        assertTrue( response._strLocation.endsWith( AdminMessageService.getMessageRelativeUrl( ) ), response._strLocation );
        AdminMessage message = AdminMessageService.getMessage( request );
        assertEquals( MESSAGE_USER_EXIST, getMessageKey( message ) );
        assertTrue( message.getBackUrl( ).endsWith( "ManageUsers.jsp?view=modifyUser&plugin_name=mylutece-database&mylutece_database_user_id=" + user.getUserId( ) ),
                message.getBackUrl( ) );
        assertEquals( strLogin, DatabaseUserHome.findByPrimaryKey( user.getUserId( ), _plugin ).getLogin( ) );
    }

    /**
     * Runs an action of a controller whose database service first creates a user with the login of the action (a concurrent creation)
     */
    private <T> T withConcurrentCreation( Object bean, Class<?> beanClass, java.util.function.Supplier<T> action )
    {
        Object instance = ( (WeldClientProxy) bean ).getMetadata( ).getContextualInstance( );
        try
        {
            Field field = beanClass.getDeclaredField( "_databaseService" );
            field.setAccessible( true );
            Object original = field.get( instance );
            field.set( instance, new ConcurrentCreationService( _databaseService ) );
            try
            {
                return action.get( );
            }
            finally
            {
                field.set( instance, original );
            }
        }
        catch( ReflectiveOperationException e )
        {
            throw new IllegalStateException( e );
        }
    }

    /**
     * Database service that creates a user with the same login just before each creation or modification
     */
    private class ConcurrentCreationService extends DatabaseService
    {
        private final DatabaseService _delegate;

        ConcurrentCreationService( DatabaseService delegate )
        {
            _delegate = delegate;
        }

        private void createConcurrentUser( String strLogin )
        {
            DatabaseUser concurrent = newUser( strLogin );
            _delegate.doCreateUser( concurrent, PASSWORD, _plugin );
            _listCreated.add( concurrent );
        }

        @Override
        public DatabaseUser doCreateUser( DatabaseUser user, String strPassword, Plugin plugin )
        {
            createConcurrentUser( user.getLogin( ) );
            _listCreated.add( user );
            return _delegate.doCreateUser( user, strPassword, plugin );
        }

        @Override
        public void doUpdateUser( DatabaseUser user, Plugin plugin )
        {
            createConcurrentUser( user.getLogin( ) );
            _delegate.doUpdateUser( user, plugin );
        }
    }

    private static String getMessageKey( AdminMessage message )
    {
        try
        {
            Field field = AdminMessage.class.getDeclaredField( "_strTextKey" );
            field.setAccessible( true );
            return (String) field.get( message );
        }
        catch( ReflectiveOperationException e )
        {
            throw new IllegalStateException( e );
        }
    }

    private static RedirectResponse withResponse( Object bean )
    {
        RedirectResponse response = new RedirectResponse( );
        try
        {
            Object instance = ( (WeldClientProxy) bean ).getMetadata( ).getContextualInstance( );
            Field field = MVCAdminJspBean.class.getDeclaredField( "_response" );
            field.setAccessible( true );
            field.set( instance, response );
        }
        catch( ReflectiveOperationException e )
        {
            throw new IllegalStateException( e );
        }

        return response;
    }

    private static class RedirectResponse extends MockHttpServletResponse
    {
        private String _strLocation;

        @Override
        public void sendRedirect( String strLocation )
        {
            _strLocation = strLocation;
        }
    }
}
