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
package fr.paris.lutece.plugins.mylutece.modules.database.authentication.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import javax.security.auth.login.LoginException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.BaseAuthentication;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUser;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUserHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.LoginAlreadyUsedException;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.LoginCaseEmulation;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.key.DatabaseUserKey;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.key.DatabaseUserKeyHome;
import fr.paris.lutece.portal.service.csv.CSVMessageDescriptor;
import fr.paris.lutece.portal.service.csv.CSVMessageLevel;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.security.LuteceUser;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.inject.Inject;

/**
 * The logins are compared without case, as the databases of the sites do (collation lutece_ci on PostgreSQL, default _ci collations on
 * MariaDB/MySQL, emulated on the HSQLDB of the tests): two logins that differ only by case are the same login, for the uniqueness and for every
 * lookup by login. The login is kept as typed, and the user gets its stored login as name whatever the case typed. Where several users match a
 * login (users created before the logins were unique), the user whose login is exactly the one typed is chosen, otherwise none.
 */
public class LoginCaseTest extends LuteceTestCase
{
    private static final String PASSWORD = "Junit-Passw0rd!";
    private static final String OTHER_PASSWORD = "Junit-Other-Passw0rd!";
    private static final String ROLE = "junit_case_role";
    private static final String OTHER_ROLE = "junit_case_other_role";
    private static final String GROUP = "junit_case_group";
    private static final String SQL_DROP_CONSTRAINT = "ALTER TABLE mylutece_database_user DROP CONSTRAINT uk_mylutece_database_user_login";
    private static final String SQL_ADD_CONSTRAINT = "ALTER TABLE mylutece_database_user ADD CONSTRAINT uk_mylutece_database_user_login UNIQUE ( login )";

    @Inject
    private DatabaseService _databaseService;
    @Inject
    private BaseAuthentication _baseAuthentication;
    private Plugin _plugin;
    private final List<DatabaseUser> _listCreated = new ArrayList<>( );

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        super.setUp( );
        _plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        LoginCaseEmulation.compareWithoutCase( _plugin );
    }

    @AfterEach
    protected void tearDown( ) throws Exception
    {
        try
        {
            removeCreatedUsers( );
        }
        finally
        {
            super.tearDown( );
        }
    }

    private void removeCreatedUsers( )
    {
        for ( DatabaseUser user : _listCreated )
        {
            if ( user.getUserId( ) > 0 )
            {
                DatabaseHome.removeRolesForUser( user.getUserId( ), _plugin );
                DatabaseHome.removeGroupsForUser( user.getUserId( ), _plugin );
                DatabaseUserKeyHome.removeByIdUser( user.getUserId( ) );
                DatabaseUserHome.remove( user, _plugin );
            }
        }
        _listCreated.clear( );
    }

    private DatabaseUser newUser( String strLogin )
    {
        DatabaseUser user = new DatabaseUser( );
        user.setLogin( strLogin );
        user.setFirstName( "first" );
        user.setLastName( "last" );
        user.setEmail( "junit@junit.invalid" );
        user.setStatus( DatabaseUser.STATUS_ACTIVATED );
        _listCreated.add( user );
        return user;
    }

    /**
     * A mixed case login, so that its lower and upper case forms differ from it
     */
    private static String newLogin( )
    {
        return "Junit" + UUID.randomUUID( ).toString( ).replace( "-", "" );
    }

    private static MockHttpServletRequest newRequest( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setRemoteAddr( "10.36.37.2" );
        return request;
    }

    /**
     * A login is kept as typed, and a login that differs only by its case is refused
     */
    @Test
    public void testCreationWithAnotherCaseIsRefused( )
    {
        String strLogin = newLogin( );
        DatabaseUser user = _databaseService.doCreateUser( newUser( strLogin ), PASSWORD, _plugin );
        assertEquals( strLogin, DatabaseUserHome.findByPrimaryKey( user.getUserId( ), _plugin ).getLogin( ) );

        DatabaseUser upper = newUser( strLogin.toUpperCase( ) );
        assertThrows( LoginAlreadyUsedException.class, ( ) -> _databaseService.doCreateUser( upper, PASSWORD, _plugin ) );
        DatabaseUser lower = newUser( strLogin.toLowerCase( ) );
        assertThrows( LoginAlreadyUsedException.class, ( ) -> _databaseService.doCreateUser( lower, PASSWORD, _plugin ) );

        // the check of a free login, made by every screen before the creation, sees the login whatever its case
        assertEquals( 1, DatabaseUserHome.findDatabaseUsersListForLogin( strLogin.toUpperCase( ), _plugin ).size( ) );
        assertEquals( user.getUserId( ), DatabaseUserHome.findDatabaseUserIdFromLogin( strLogin.toLowerCase( ), _plugin ) );
    }

    /**
     * Changing a login to the login of another user with another case is refused; changing only the case of its own login is allowed
     */
    @Test
    public void testModificationWithAnotherCase( )
    {
        String strLogin = newLogin( );
        String strOtherLogin = newLogin( );
        DatabaseUser user = _databaseService.doCreateUser( newUser( strLogin ), PASSWORD, _plugin );
        DatabaseUser other = _databaseService.doCreateUser( newUser( strOtherLogin ), PASSWORD, _plugin );

        // the check of the back office before the update
        assertTrue( DatabaseUserHome.isLoginUsedByAnotherUser( strLogin.toUpperCase( ), other.getUserId( ), _plugin ) );
        assertFalse( DatabaseUserHome.isLoginUsedByAnotherUser( strOtherLogin.toUpperCase( ), other.getUserId( ), _plugin ) );
        assertFalse( DatabaseUserHome.isLoginUsedByAnotherUser( strLogin.toLowerCase( ), user.getUserId( ), _plugin ) );

        other.setLogin( strLogin.toUpperCase( ) );
        assertThrows( LoginAlreadyUsedException.class, ( ) -> _databaseService.doUpdateUser( other, _plugin ) );
        assertEquals( strOtherLogin, DatabaseUserHome.findByPrimaryKey( other.getUserId( ), _plugin ).getLogin( ) );

        other.setLogin( strOtherLogin.toUpperCase( ) );
        _databaseService.doUpdateUser( other, _plugin );
        assertEquals( strOtherLogin.toUpperCase( ), DatabaseUserHome.findByPrimaryKey( other.getUserId( ), _plugin ).getLogin( ) );
        assertEquals( other.getUserId( ), DatabaseUserHome.findDatabaseUserIdFromLogin( strOtherLogin, _plugin ) );
    }

    /**
     * A user authenticates with its login typed in another case, gets its roles and groups, and is named with its stored login
     *
     * @throws Exception
     *             if the authentication fails
     */
    @Test
    public void testAuthenticationWithAnotherCase( ) throws Exception
    {
        String strLogin = newLogin( );
        DatabaseUser user = _databaseService.doCreateUser( newUser( strLogin ), PASSWORD, _plugin );
        DatabaseHome.addRoleForUser( user.getUserId( ), ROLE, _plugin );
        DatabaseHome.addGroupForUser( user.getUserId( ), GROUP, _plugin );
        DatabaseUserKey key = new DatabaseUserKey( );
        key.setKey( UUID.randomUUID( ).toString( ) );
        key.setUserId( user.getUserId( ) );
        DatabaseUserKeyHome.create( key );

        String strTyped = strLogin.toUpperCase( );
        assertTrue( DatabaseUserHome.checkPassword( strTyped, PASSWORD, _plugin ) );
        assertTrue( _databaseService.isUserActive( strTyped, _plugin ) );
        assertEquals( List.of( ROLE ), DatabaseHome.findUserRolesFromLogin( strTyped, _plugin ) );
        assertEquals( List.of( GROUP ), DatabaseHome.findUserGroupsFromLogin( strTyped, _plugin ) );
        assertEquals( user.getUserId( ), DatabaseHome.findUserIdFromLogin( strTyped, _plugin ) );
        assertEquals( key.getKey( ), DatabaseUserKeyHome.findKeyByLogin( strTyped ).getKey( ) );
        assertEquals( strLogin, DatabaseHome.findLuteceUserByLogin( strTyped, _plugin, _baseAuthentication ).getName( ) );

        LuteceUser luteceUser = _baseAuthentication.processLogin( strTyped, PASSWORD, newRequest( ) );
        assertNotNull( luteceUser );
        assertEquals( strLogin, luteceUser.getName( ), "the session user is named with the stored login, not the typed one" );
        assertTrue( Arrays.asList( luteceUser.getRoles( ) ).contains( ROLE ), Arrays.toString( luteceUser.getRoles( ) ) );
    }

    /**
     * Two users whose logins differ only by case (created before the logins were unique, the unique constraint being then absent): the user whose
     * login is exactly the one typed is chosen, and its data only; a login matching both without an exact match designates no user and is refused
     * as a wrong password
     */
    @Test
    public void testExactMatchFirstWhenSeveralUsersMatch( )
    {
        String strLogin = newLogin( );
        String strUpper = strLogin.toUpperCase( );
        LoginCaseEmulation.execute( SQL_DROP_CONSTRAINT, _plugin );

        try
        {
            DatabaseUser first = _databaseService.doCreateUser( newUser( strLogin ), PASSWORD, _plugin );
            DatabaseUser second = _databaseService.doCreateUser( newUser( strUpper ), OTHER_PASSWORD, _plugin );
            DatabaseHome.addRoleForUser( first.getUserId( ), ROLE, _plugin );
            DatabaseHome.addRoleForUser( second.getUserId( ), OTHER_ROLE, _plugin );
            assertEquals( 2, DatabaseUserHome.findDatabaseUsersListForLogin( strLogin.toLowerCase( ), _plugin ).size( ) );

            assertEquals( first.getUserId( ), DatabaseUserHome.findDatabaseUserIdFromLogin( strLogin, _plugin ) );
            assertEquals( second.getUserId( ), DatabaseUserHome.findDatabaseUserIdFromLogin( strUpper, _plugin ) );
            assertEquals( List.of( ROLE ), DatabaseHome.findUserRolesFromLogin( strLogin, _plugin ) );
            assertEquals( List.of( OTHER_ROLE ), DatabaseHome.findUserRolesFromLogin( strUpper, _plugin ) );
            assertTrue( DatabaseUserHome.checkPassword( strUpper, OTHER_PASSWORD, _plugin ) );
            assertFalse( DatabaseUserHome.checkPassword( strUpper, PASSWORD, _plugin ) );
            assertEquals( strUpper, DatabaseHome.findLuteceUserByLogin( strUpper, _plugin, _baseAuthentication ).getName( ) );

            String strNoExactMatch = strLogin.toLowerCase( );
            assertNull( DatabaseUserHome.findDatabaseUserByLogin( strNoExactMatch, _plugin ) );
            assertEquals( 0, DatabaseUserHome.findDatabaseUserIdFromLogin( strNoExactMatch, _plugin ) );
            assertEquals( -1, DatabaseHome.findUserIdFromLogin( strNoExactMatch, _plugin ) );
            assertTrue( DatabaseHome.findUserRolesFromLogin( strNoExactMatch, _plugin ).isEmpty( ) );
            assertFalse( DatabaseUserHome.checkPassword( strNoExactMatch, PASSWORD, _plugin ) );
            assertFalse( _databaseService.isUserActive( strNoExactMatch, _plugin ) );
            assertNull( DatabaseHome.findLuteceUserByLogin( strNoExactMatch, _plugin, _baseAuthentication ) );
            assertThrows( LoginException.class, ( ) -> _baseAuthentication.processLogin( strNoExactMatch, PASSWORD, newRequest( ) ) );

            assertTrue( DatabaseUserHome.findDuplicatedLoginUserIds( _plugin ).contains( List.of( first.getUserId( ), second.getUserId( ) ) ) );
        }
        finally
        {
            removeCreatedUsers( );
            LoginCaseEmulation.execute( SQL_ADD_CONSTRAINT, _plugin );
        }
    }

    /**
     * The startup check reports a column that compares the logins with case (a PostgreSQL column not converted yet, a MariaDB column with a _bin
     * collation)
     */
    @Test
    public void testStartupCheckReportsLoginComparedWithCase( )
    {
        _databaseService.doCreateUser( newUser( newLogin( ) ), PASSWORD, _plugin );
        assertEquals( Boolean.TRUE, DatabaseUserHome.isLoginComparedWithoutCase( _plugin ) );
        assertNull( LoginUniqueConstraintCheck.check( _plugin ) );

        LoginCaseEmulation.compareWithCase( _plugin );

        try
        {
            assertEquals( Boolean.FALSE, DatabaseUserHome.isLoginComparedWithoutCase( _plugin ) );
            String strMessage = LoginUniqueConstraintCheck.check( _plugin );
            assertNotNull( strMessage );
            assertTrue( strMessage.contains( LoginUniqueConstraintCheck.MESSAGE_LOGIN_COMPARED_WITH_CASE ), strMessage );
        }
        finally
        {
            LoginCaseEmulation.compareWithoutCase( _plugin );
        }
    }

    /**
     * An import of two lines whose logins differ only by case creates the first user and reports the second line as a login already used
     *
     * @throws IOException
     *             if the file cannot be written
     */
    @Test
    public void testImportOfTwoLinesDifferingOnlyByCase( ) throws IOException
    {
        String strLogin = newLogin( );
        Path file = Files.createTempFile( "junit-import", ".csv" );

        try
        {
            Files.write( file, List.of( strLogin + ";last;first;junit1@junit.invalid;0;;", strLogin.toUpperCase( ) + ";last;first;junit2@junit.invalid;0;;" ),
                    StandardCharsets.UTF_8 );
            ImportDatabaseUserService importService = new ImportDatabaseUserService( );
            importService.setCSVSeparator( ';' );

            List<CSVMessageDescriptor> listMessages = importService.readCSVFile( file.toString( ), 0, false, false, false, Locale.ENGLISH,
                    "http://localhost/" );

            DatabaseUser created = DatabaseUserHome.findDatabaseUserByLogin( strLogin, _plugin );
            assertNotNull( created, listMessages.toString( ) );
            _listCreated.add( created );
            assertEquals( strLogin, created.getLogin( ) );
            assertEquals( 1, DatabaseUserHome.findDatabaseUsersListForLogin( strLogin.toLowerCase( ), _plugin ).size( ) );
            assertTrue( listMessages.stream( ).anyMatch( message -> ( message.getMessageLevel( ) == CSVMessageLevel.ERROR ) && ( message.getLineNumber( ) == 2 ) ),
                    listMessages.stream( ).map( message -> message.getLineNumber( ) + " " + message.getMessageLevel( ) + " " + message.getMessageContent( ) )
                            .toList( ).toString( ) );
        }
        finally
        {
            Files.deleteIfExists( file );
        }
    }
}
