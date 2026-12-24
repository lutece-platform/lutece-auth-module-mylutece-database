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
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUser;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUserHome;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.util.sql.TransactionManager;
import jakarta.inject.Inject;

/**
 * The anonymized login of a user is unique: when it is already the login of another user (an anonymized user who had the same login), another
 * anonymized login is used; when none can be stored, the user is left unchanged
 */
public class DatabaseAnonymizationLoginTest extends LuteceTestCase
{
    private static final String PASSWORD = "Junit-Passw0rd!";
    private static final String ROLE = "junit_anonymization_role";

    @Inject
    private DatabaseAnonymizationService _anonymizationService;
    @Inject
    private DatabaseService _databaseService;
    private Plugin _plugin;
    private String _strAlgorithm;
    private final List<DatabaseUser> _listCreated = new ArrayList<>( );

    @BeforeEach
    protected void setUp( ) throws Exception
    {
        super.setUp( );
        _plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        _strAlgorithm = AppPropertiesService.getProperty( "security.anonymization.encryptAlgo", "SHA-256" );
    }

    @AfterEach
    protected void tearDown( ) throws Exception
    {
        try
        {
            if ( TransactionManager.getCurrentTransaction( _plugin ) != null )
            {
                TransactionManager.rollBack( _plugin );
            }
            for ( DatabaseUser user : _listCreated )
            {
                DatabaseHome.removeRolesForUser( user.getUserId( ), _plugin );
                DatabaseUserHome.remove( user, _plugin );
            }
            _listCreated.clear( );
        }
        finally
        {
            super.tearDown( );
        }
    }

    private DatabaseUser createUser( String strLogin )
    {
        DatabaseUser user = new DatabaseUser( );
        user.setLogin( strLogin );
        user.setFirstName( "first" );
        user.setLastName( "last" );
        user.setEmail( "junit@junit.invalid" );
        user.setStatus( DatabaseUser.STATUS_ACTIVATED );
        _databaseService.doCreateUser( user, PASSWORD, _plugin );
        _listCreated.add( user );
        return user;
    }

    private DatabaseUser createUserToAnonymize( )
    {
        DatabaseUser user = createUser( "junit" + UUID.randomUUID( ).toString( ).replace( "-", "" ) );
        DatabaseHome.addRoleForUser( user.getUserId( ), ROLE, _plugin );
        return user;
    }

    /**
     * The anonymization service outside of any transaction: the mock transaction registry of the tests reports an unknown status, which the core
     * counts as a transaction in progress
     */
    private static DatabaseAnonymizationService serviceOutsideTransaction( )
    {
        return new DatabaseAnonymizationService( )
        {
            @Override
            boolean isTransactionInProgress( )
            {
                return false;
            }
        };
    }

    private String anonymizedLogin( DatabaseUser user, int nAttempt )
    {
        return DatabaseAnonymizationService.getAnonymizedLogin( user.getLogin( ), user.getUserId( ), nAttempt, _strAlgorithm );
    }

    private void assertUnchanged( DatabaseUser user )
    {
        DatabaseUser stored = DatabaseUserHome.findByPrimaryKey( user.getUserId( ), _plugin );
        assertEquals( user.getLogin( ), stored.getLogin( ) );
        assertEquals( "last", stored.getLastName( ) );
        assertEquals( DatabaseUser.STATUS_ACTIVATED, stored.getStatus( ) );
        assertEquals( List.of( ROLE ), DatabaseHome.findUserRolesFromLogin( user.getLogin( ), _plugin ) );
    }

    /**
     * A user whose login was used by a user anonymized before gets another anonymized login
     */
    @Test
    public void testAnonymizedLoginAlreadyUsed( )
    {
        DatabaseUser user = createUserToAnonymize( );
        DatabaseUser other = createUser( anonymizedLogin( user, 0 ) );

        serviceOutsideTransaction( ).anonymizeUser( user.getUserId( ), Locale.FRENCH );

        DatabaseUser stored = DatabaseUserHome.findByPrimaryKey( user.getUserId( ), _plugin );
        assertEquals( anonymizedLogin( user, 1 ), stored.getLogin( ) );
        assertEquals( DatabaseUser.STATUS_ANONYMIZED, stored.getStatus( ) );
        assertTrue( DatabaseHome.findUserRolesFromLogin( stored.getLogin( ), _plugin ).isEmpty( ) );
        assertEquals( other.getLogin( ), DatabaseUserHome.findByPrimaryKey( other.getUserId( ), _plugin ).getLogin( ) );
    }

    /**
     * Without a free anonymized login among the attempts, the user is left unchanged: login, other fields, status and roles
     */
    @Test
    public void testEveryAnonymizedLoginAlreadyUsed( )
    {
        DatabaseUser user = createUserToAnonymize( );
        for ( int nAttempt = 0; nAttempt < DatabaseAnonymizationService.MAX_ANONYMIZED_LOGIN_ATTEMPTS; nAttempt++ )
        {
            createUser( anonymizedLogin( user, nAttempt ) );
        }

        serviceOutsideTransaction( ).anonymizeUser( user.getUserId( ), Locale.FRENCH );

        assertUnchanged( user );
    }

    /**
     * Within a transaction, the refused anonymized login rolls the transaction back and the user is left unchanged
     */
    @Test
    public void testAnonymizedLoginAlreadyUsedWithinATransaction( )
    {
        DatabaseUser user = createUserToAnonymize( );
        createUser( anonymizedLogin( user, 0 ) );

        TransactionManager.beginTransaction( _plugin );
        _anonymizationService.anonymizeUser( user.getUserId( ), Locale.FRENCH );

        assertNull( TransactionManager.getCurrentTransaction( _plugin ), "the transaction is rolled back" );
        assertUnchanged( user );
    }

    /**
     * Without collision the login is the encrypted login, as before
     */
    @Test
    public void testAnonymizedLogin( )
    {
        DatabaseUser user = createUserToAnonymize( );

        serviceOutsideTransaction( ).anonymizeUser( user.getUserId( ), Locale.FRENCH );

        DatabaseUser stored = DatabaseUserHome.findByPrimaryKey( user.getUserId( ), _plugin );
        assertEquals( anonymizedLogin( user, 0 ), stored.getLogin( ) );
        assertEquals( DatabaseUser.STATUS_ANONYMIZED, stored.getStatus( ) );
    }
}
