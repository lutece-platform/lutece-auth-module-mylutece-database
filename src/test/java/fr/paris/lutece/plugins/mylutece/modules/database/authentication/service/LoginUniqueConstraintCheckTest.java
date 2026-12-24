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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUser;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUserHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.LoginAlreadyUsedException;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.LoginCaseEmulation;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.password.IPasswordFactory;
import fr.paris.lutece.util.sql.DAOUtil;
import jakarta.inject.Inject;

/**
 * The database refuses two users with the same login (unique constraint), the service answers with a LoginAlreadyUsedException, and the startup check
 * finds the shared logins of a database where the constraint is absent
 */
public class LoginUniqueConstraintCheckTest extends LuteceTestCase
{
    private static final String SQL_DROP_CONSTRAINT = "ALTER TABLE mylutece_database_user DROP CONSTRAINT uk_mylutece_database_user_login";
    private static final String SQL_ADD_CONSTRAINT = "ALTER TABLE mylutece_database_user ADD CONSTRAINT uk_mylutece_database_user_login UNIQUE ( login )";

    @Inject
    private DatabaseService _databaseService;
    @Inject
    private IPasswordFactory _passwordFactory;
    private Plugin _plugin;
    private final List<DatabaseUser> _listCreated = new ArrayList<>( );

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        super.setUp( );
        _plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        // the logins compared without case, as on the databases of the sites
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
                DatabaseUserHome.remove( user, _plugin );
            }
        }
        _listCreated.clear( );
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
        user.setEmail( "junit@junit.invalid" );
        _listCreated.add( user );
        return user;
    }

    private void execute( String strSql )
    {
        try ( DAOUtil daoUtil = new DAOUtil( strSql, _plugin ) )
        {
            daoUtil.executeUpdate( );
        }
    }

    /**
     * The installation script gives the constraint
     */
    @Test
    public void testConstraintIsPresentAfterInstallation( )
    {
        assertTrue( DatabaseUserHome.hasLoginUniqueConstraint( _plugin ) );
        assertNull( LoginUniqueConstraintCheck.check( _plugin ) );
    }

    /**
     * A second creation with the same login is refused by the database: the service throws LoginAlreadyUsedException and a single user has the login
     */
    @Test
    public void testSecondCreationWithTheSameLoginIsRefused( )
    {
        String strLogin = newLogin( );
        _databaseService.doCreateUser( newUser( strLogin ), "Junit-Passw0rd!", _plugin );

        DatabaseUser second = newUser( strLogin );
        assertThrows( LoginAlreadyUsedException.class, ( ) -> _databaseService.doCreateUser( second, "Junit-Passw0rd!", _plugin ) );
        assertEquals( 1, DatabaseUserHome.findDatabaseUsersListForLogin( strLogin, _plugin ).size( ) );
    }

    /**
     * Changing the login of a user to the login of another user is refused by the database, the user keeps its login
     */
    @Test
    public void testModificationToALoginAlreadyUsedIsRefused( )
    {
        String strLogin = newLogin( );
        String strOtherLogin = newLogin( );
        _databaseService.doCreateUser( newUser( strLogin ), "Junit-Passw0rd!", _plugin );
        DatabaseUser other = _databaseService.doCreateUser( newUser( strOtherLogin ), "Junit-Passw0rd!", _plugin );

        other.setLogin( strLogin );
        assertThrows( LoginAlreadyUsedException.class, ( ) -> _databaseService.doUpdateUser( other, _plugin ) );
        assertEquals( strOtherLogin, DatabaseUserHome.findByPrimaryKey( other.getUserId( ), _plugin ).getLogin( ) );
    }

    /**
     * Without the constraint (a database whose logins were shared before the upgrade), the check finds each shared login and logs the identifiers of
     * its users, never the login
     */
    @Test
    public void testSharedLoginsAreFoundWhenTheConstraintIsAbsent( )
    {
        String strShared = newLogin( );
        String strOtherShared = newLogin( );
        execute( SQL_DROP_CONSTRAINT );

        try
        {
            assertFalse( DatabaseUserHome.hasLoginUniqueConstraint( _plugin ) );

            int nId1 = DatabaseUserHome.create( newUser( strShared ), _passwordFactory.getPasswordFromCleartext( "a" ), _plugin ).getUserId( );
            DatabaseUserHome.create( newUser( newLogin( ) ), _passwordFactory.getPasswordFromCleartext( "a" ), _plugin );
            int nId2 = DatabaseUserHome.create( newUser( strShared ), _passwordFactory.getPasswordFromCleartext( "a" ), _plugin ).getUserId( );
            int nId3 = DatabaseUserHome.create( newUser( strOtherShared ), _passwordFactory.getPasswordFromCleartext( "a" ), _plugin ).getUserId( );
            int nId4 = DatabaseUserHome.create( newUser( strOtherShared ), _passwordFactory.getPasswordFromCleartext( "a" ), _plugin ).getUserId( );
            int nId5 = DatabaseUserHome.create( newUser( strShared ), _passwordFactory.getPasswordFromCleartext( "a" ), _plugin ).getUserId( );

            List<List<Integer>> listGroups = DatabaseUserHome.findDuplicatedLoginUserIds( _plugin );
            assertEquals( List.of( List.of( nId1, nId2, nId5 ), List.of( nId3, nId4 ) ), listGroups );

            String strMessage = LoginUniqueConstraintCheck.check( _plugin );
            assertNotNull( strMessage );
            assertTrue( strMessage.contains( "2 login(s)" ), strMessage );
            assertTrue( strMessage.contains( List.of( nId1, nId2, nId5 ).toString( ) ), strMessage );
            assertTrue( strMessage.contains( List.of( nId3, nId4 ).toString( ) ), strMessage );
            assertFalse( strMessage.contains( strShared ) || strMessage.contains( strOtherShared ), "no login in the log" );
        }
        finally
        {
            removeCreatedUsers( );
            execute( SQL_ADD_CONSTRAINT );
        }

        assertTrue( DatabaseUserHome.hasLoginUniqueConstraint( _plugin ) );
    }

    /**
     * The message of a database without shared login but without the constraint
     */
    @Test
    public void testMessageWithoutSharedLogin( )
    {
        String strMessage = LoginUniqueConstraintCheck.buildMessage( List.of( ) );
        assertTrue( strMessage.contains( "uk_mylutece_database_user_login" ), strMessage );
        assertTrue( strMessage.contains( "No login is shared" ), strMessage );
    }
}
