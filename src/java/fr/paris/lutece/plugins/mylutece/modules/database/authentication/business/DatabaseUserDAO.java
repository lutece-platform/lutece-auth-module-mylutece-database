/*
 * Copyright (c) 2002-2021, City of Paris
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
package fr.paris.lutece.plugins.mylutece.modules.database.authentication.business;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.apache.commons.collections.CollectionUtils;

import fr.paris.lutece.portal.service.database.PluginConnectionService;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.util.password.IPassword;
import fr.paris.lutece.util.password.IPasswordFactory;
import fr.paris.lutece.util.sql.DAOUtil;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * This class provides Data Access methods for databaseUser objects
 */
@ApplicationScoped
@Named( "mylutece-database.databaseUserDAO" )
public class DatabaseUserDAO implements IDatabaseUserDAO
{
    // Constants
    private static final String PERCENT = "%";
    private static final String SQL_QUERY_SELECT = " SELECT mylutece_database_user_id, login, name_family, name_given, email, is_active, account_max_valid_date FROM mylutece_database_user WHERE mylutece_database_user_id = ?";
    private static final String SQL_QUERY_INSERT = " INSERT INTO mylutece_database_user ( login, name_family, name_given, email, is_active, password, password_max_valid_date, account_max_valid_date ) VALUES ( ?, ?, ?, ?, ?, ?, ?, ? ) ";
    private static final String SQL_QUERY_DELETE = " DELETE FROM mylutece_database_user WHERE mylutece_database_user_id = ?  ";
    private static final String SQL_QUERY_UPDATE = " UPDATE mylutece_database_user SET login = ?, name_family = ?, name_given = ?, email = ?, is_active = ? WHERE mylutece_database_user_id = ? ";
    private static final String SQL_QUERY_UPDATE_PASSWORD = " UPDATE mylutece_database_user SET password = ?, password_max_valid_date = ? WHERE mylutece_database_user_id = ? ";
    private static final String SQL_QUERY_UPDATE_RESET_PASSWORD = " UPDATE mylutece_database_user SET reset_password = ? WHERE mylutece_database_user_id = ? ";
    private static final String SQL_QUERY_SELECTALL = " SELECT mylutece_database_user_id, login, name_family, name_given, email, is_active, account_max_valid_date, password_max_valid_date FROM mylutece_database_user ORDER BY name_family, login";
    private static final String SQL_QUERY_SELECTALL_FOR_LOGIN = " SELECT mylutece_database_user_id, login, name_family, name_given, email, is_active FROM mylutece_database_user WHERE login = ? ";
    private static final String SQL_QUERY_SELECTALL_FOR_EMAIL = " SELECT mylutece_database_user_id, login, name_family, name_given, email, is_active FROM mylutece_database_user WHERE email = ? ";
    private static final String SQL_QUERY_CHECK_PASSWORD_FOR_USER_ID = " SELECT password FROM mylutece_database_user WHERE mylutece_database_user_id = ?";
    private static final String SQL_QUERY_SELECT_USER_FROM_SEARCH = " SELECT mylutece_database_user_id, login, name_family, name_given, email, is_active FROM mylutece_database_user "
            + " WHERE login LIKE ? AND name_family LIKE ? and name_given LIKE ? AND email LIKE ? ORDER BY name_family ";
    private static final String SQL_SELECT_USER_PASSWORD_HISTORY = "SELECT password FROM mylutece_database_user_password_history WHERE mylutece_database_user_id = ? ORDER BY date_password_change desc";
    private static final String SQL_COUNT_USER_PASSWORD_HISTORY = "SELECT COUNT(*) FROM mylutece_database_user_password_history WHERE mylutece_database_user_id = ? AND date_password_change > ?";
    private static final String SQL_INSERT_PASSWORD_HISTORY = "INSERT INTO mylutece_database_user_password_history (mylutece_database_user_id, password) VALUES ( ?, ? ) ";
    private static final String SQL_DELETE_PASSWORD_HISTORY = "DELETE FROM mylutece_database_user_password_history WHERE mylutece_database_user_id = ?";
    private static final String SQL_QUERY_SELECT_EXPIRED_USER_ID = "SELECT mylutece_database_user_id FROM mylutece_database_user WHERE is_active = ?";
    private static final String SQL_QUERY_SELECT_EXPIRED_LIFE_TIME_USER_ID = "SELECT mylutece_database_user_id FROM mylutece_database_user WHERE account_max_valid_date < ? and is_active < ? ";
    private static final String SQL_QUERY_SELECT_USER_ID_FIRST_ALERT = "SELECT mylutece_database_user_id FROM mylutece_database_user WHERE nb_alerts_sent = 0 and is_active < ? and account_max_valid_date < ? ";
    private static final String SQL_QUERY_SELECT_USER_ID_OTHER_ALERT = "SELECT mylutece_database_user_id FROM mylutece_database_user "
            + "WHERE nb_alerts_sent > 0 and nb_alerts_sent <= ? and is_active < ? and (account_max_valid_date + nb_alerts_sent * ?) < ? ";
    private static final String SQL_QUERY_SELECT_USER_ID_PASSWORD_EXPIRED = " SELECT mylutece_database_user_id FROM mylutece_database_user WHERE password_max_valid_date < ? AND reset_password = 0 ";
    private static final String SQL_QUERY_UPDATE_STATUS = " UPDATE mylutece_database_user SET is_active = ? WHERE mylutece_database_user_id IN ( ";
    private static final String SQL_QUERY_UPDATE_NB_ALERT = " UPDATE mylutece_database_user SET nb_alerts_sent = nb_alerts_sent + 1 WHERE mylutece_database_user_id IN ( ";
    private static final String SQL_QUERY_UPDATE_RESET_PASSWORD_LIST_ID = " UPDATE mylutece_database_user SET reset_password = 1 WHERE mylutece_database_user_id IN ( ";
    private static final String SQL_QUERY_UPDATE_LAST_LOGGIN_DATE = " UPDATE mylutece_database_user SET last_login = ? WHERE mylutece_database_user_id = ? ";
    private static final String SQL_QUERY_UPDATE_REACTIVATE_ACCOUNT = " UPDATE mylutece_database_user SET nb_alerts_sent = 0, account_max_valid_date = ? WHERE mylutece_database_user_id = ? ";
    private static final String SQL_QUERY_SELECT_NB_ALERT_SENT = " SELECT nb_alerts_sent FROM mylutece_database_user WHERE mylutece_database_user_id = ? ";
    private static final String SQL_QUERY_SELECT_BY_IDS = " SELECT mylutece_database_user_id, login, name_family, name_given, email, is_active, account_max_valid_date FROM mylutece_database_user WHERE mylutece_database_user_id IN ( ";
    // LOWER( login ): the logins differing only by case are found also where the column still compares with case
    private static final String SQL_QUERY_SELECT_DUPLICATED_LOGIN_USER_IDS = " SELECT u.mylutece_database_user_id, d.id_first FROM mylutece_database_user u "
            + " INNER JOIN ( SELECT LOWER( login ) AS login_lower, MIN( mylutece_database_user_id ) AS id_first FROM mylutece_database_user GROUP BY LOWER( login ) HAVING COUNT(*) > 1 ) d "
            + " ON LOWER( u.login ) = d.login_lower ORDER BY d.id_first, u.mylutece_database_user_id ";
    // the first and the last logins: comparing LOWER( login ) with UPPER( login ) to find a login with letters would itself be made without case
    private static final String SQL_QUERY_SELECT_FIRST_AND_LAST_LOGINS = " SELECT MIN( login ), MAX( login ) FROM mylutece_database_user ";
    private static final String SQL_QUERY_COUNT_LOGIN = " SELECT COUNT(*) FROM mylutece_database_user WHERE login = ? ";
    private static final String TABLE_USER = "mylutece_database_user";
    private static final String COLUMN_LOGIN = "login";
    private static final String CONSTANT_CLOSE_PARENTHESIS = " ) ";
    private static final String CONSTANT_COMMA = ", ";

    @Inject
    private IPasswordFactory _passwordFactory;

    @Inject
    private IDatabaseUserFactory _databaseUserFactory;
    
    /**
     * {@inheritDoc}
     */
    @Override
    public void insert( DatabaseUser databaseUser, IPassword password, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_INSERT, Statement.RETURN_GENERATED_KEYS, plugin ) )
        {
            daoUtil.setString( 1, databaseUser.getLogin( ) );
            daoUtil.setString( 2, databaseUser.getLastName( ) );
            daoUtil.setString( 3, databaseUser.getFirstName( ) );
            daoUtil.setString( 4, databaseUser.getEmail( ) );
            daoUtil.setInt( 5, databaseUser.getStatus( ) );
            daoUtil.setString( 6, password.getStorableRepresentation( ) );
            daoUtil.setTimestamp( 7, databaseUser.getPasswordMaxValidDate( ) );

            if ( databaseUser.getAccountMaxValidDate( ) == null )
            {
                daoUtil.setLongNull( 8 );
            }
            else
            {
                daoUtil.setLong( 8, databaseUser.getAccountMaxValidDate( ).getTime( ) );
            }

            executeUpdateOfLogin( daoUtil );

            if ( daoUtil.nextGeneratedKey( ) )
            {
                databaseUser.setUserId( daoUtil.getGeneratedKeyInt( 1 ) );
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public DatabaseUser load( int nUserId, Plugin plugin )
    {
        DatabaseUser databaseUser = null;
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT, plugin ) )
        {
            daoUtil.setInt( 1, nUserId );
            daoUtil.executeQuery( );

            if ( daoUtil.next( ) )
            {
                databaseUser = _databaseUserFactory.newDatabaseUser( );
                databaseUser.setUserId( daoUtil.getInt( 1 ) );
                databaseUser.setLogin( daoUtil.getString( 2 ) );
                databaseUser.setLastName( daoUtil.getString( 3 ) );
                databaseUser.setFirstName( daoUtil.getString( 4 ) );
                databaseUser.setEmail( daoUtil.getString( 5 ) );
                databaseUser.setStatus( daoUtil.getInt( 6 ) );

                long accountTime = daoUtil.getLong( 7 );

                if ( accountTime > 0 )
                {
                    databaseUser.setAccountMaxValidDate( new Timestamp( accountTime ) );
                }
            }
        }
        return databaseUser;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void delete( DatabaseUser databaseUser, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_DELETE, plugin ) )
        {
            daoUtil.setInt( 1, databaseUser.getUserId( ) );
            daoUtil.executeUpdate( );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void store( DatabaseUser databaseUser, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_UPDATE, plugin ) )
        {
            daoUtil.setString( 1, databaseUser.getLogin( ) );
            daoUtil.setString( 2, databaseUser.getLastName( ) );
            daoUtil.setString( 3, databaseUser.getFirstName( ) );
            daoUtil.setString( 4, databaseUser.getEmail( ) );
            daoUtil.setInt( 5, databaseUser.getStatus( ) );

            daoUtil.setInt( 6, databaseUser.getUserId( ) );

            // the unique constraint on the login refuses a login already used by another user: reported by the core without a critical log
            if ( !daoUtil.executeUpdateUnlessConstraintViolation( ) )
            {
                throw new LoginAlreadyUsedException( );
            }
        }
    }

    /**
     * Executes the insertion of a user: the unique constraint on the login refuses a login already used by another user (two requests with the same
     * login made at the same time both pass the check of the free login). DAOUtil.executeUpdateUnlessConstraintViolation does not read the
     * generated keys, which the insertion needs: the violation is detected from the error of executeUpdate.
     *
     * @param daoUtil
     *            the request, ready to be executed
     * @throws LoginAlreadyUsedException
     *             if the database refuses the request because of an integrity constraint
     */
    private static void executeUpdateOfLogin( DAOUtil daoUtil )
    {
        try
        {
            daoUtil.executeUpdate( );
        }
        catch( AppException e )
        {
            if ( LoginAlreadyUsedException.isIntegrityConstraintViolation( e ) )
            {
                throw new LoginAlreadyUsedException( e );
            }

            throw e;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasLoginUniqueConstraint( Plugin plugin )
    {
        PluginConnectionService connectionService = plugin.getConnectionService( );
        Connection connection = connectionService.getConnection( );

        try
        {
            DatabaseMetaData metaData = connection.getMetaData( );

            // the case of the stored table name depends on the database: lower case (MariaDB, MySQL, PostgreSQL) or upper case (HSQLDB)
            for ( String strTable : new String [ ] {
                    TABLE_USER, TABLE_USER.toUpperCase( Locale.ROOT )
            } )
            {
                if ( hasUniqueIndexOnLoginOnly( metaData, connection.getCatalog( ), connection.getSchema( ), strTable ) )
                {
                    return true;
                }
            }

            return false;
        }
        catch( SQLException e )
        {
            throw new AppException( "Unable to read the indexes of " + TABLE_USER, e );
        }
        finally
        {
            connectionService.freeConnection( connection );
        }
    }

    /**
     * Tells whether a table has a unique index made of the login column only
     *
     * @param metaData
     *            the metadata of the database
     * @param strCatalog
     *            the catalog of the connection
     * @param strSchema
     *            the schema of the connection
     * @param strTable
     *            the table name
     * @return true if such an index exists
     * @throws SQLException
     *             if the metadata cannot be read
     */
    private static boolean hasUniqueIndexOnLoginOnly( DatabaseMetaData metaData, String strCatalog, String strSchema, String strTable ) throws SQLException
    {
        // index name -> true while every column of the index is the login
        Map<String, Boolean> mapUniqueIndexes = new HashMap<>( );

        try ( ResultSet resultSet = metaData.getIndexInfo( strCatalog, strSchema, strTable, true, false ) )
        {
            while ( resultSet.next( ) )
            {
                String strIndex = resultSet.getString( "INDEX_NAME" );
                String strColumn = resultSet.getString( "COLUMN_NAME" );

                if ( ( strIndex != null ) && !resultSet.getBoolean( "NON_UNIQUE" ) )
                {
                    mapUniqueIndexes.merge( strIndex, COLUMN_LOGIN.equalsIgnoreCase( strColumn ), Boolean::logicalAnd );
                }
            }
        }

        return mapUniqueIndexes.containsValue( Boolean.TRUE );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<List<Integer>> findDuplicatedLoginUserIds( Plugin plugin )
    {
        List<List<Integer>> listGroups = new ArrayList<>( );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_DUPLICATED_LOGIN_USER_IDS, plugin ) )
        {
            daoUtil.executeQuery( );

            int nCurrentGroup = -1;
            List<Integer> listCurrent = null;

            while ( daoUtil.next( ) )
            {
                int nIdUser = daoUtil.getInt( 1 );
                int nIdFirst = daoUtil.getInt( 2 );

                if ( ( listCurrent == null ) || ( nIdFirst != nCurrentGroup ) )
                {
                    listCurrent = new ArrayList<>( );
                    listGroups.add( listCurrent );
                    nCurrentGroup = nIdFirst;
                }

                listCurrent.add( nIdUser );
            }
        }

        return listGroups;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean isLoginComparedWithoutCase( Plugin plugin )
    {
        String strLogin = null;

        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_FIRST_AND_LAST_LOGINS, plugin ) )
        {
            daoUtil.executeQuery( );

            if ( daoUtil.next( ) )
            {
                strLogin = hasLetter( daoUtil.getString( 1 ) ) ? daoUtil.getString( 1 ) : daoUtil.getString( 2 );
            }
        }

        if ( !hasLetter( strLogin ) )
        {
            return null;
        }

        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_COUNT_LOGIN, plugin ) )
        {
            daoUtil.setString( 1, swapCase( strLogin ) );
            daoUtil.executeQuery( );

            return daoUtil.next( ) && ( daoUtil.getInt( 1 ) > 0 );
        }
    }

    /**
     * Tell whether a login has a letter whose case can be swapped
     *
     * @param strLogin
     *            the login, possibly null
     * @return true if swapping the case of its letters changes it
     */
    private static boolean hasLetter( String strLogin )
    {
        return ( strLogin != null ) && !strLogin.equals( swapCase( strLogin ) );
    }

    /**
     * Swap the case of every letter of a string
     *
     * @param strValue
     *            the string
     * @return the string, each lower case letter in upper case and each upper case letter in lower case
     */
    static String swapCase( String strValue )
    {
        StringBuilder sbSwapped = new StringBuilder( strValue.length( ) );

        strValue.codePoints( ).forEach( nCodePoint -> sbSwapped.appendCodePoint(
                Character.isUpperCase( nCodePoint ) ? Character.toLowerCase( nCodePoint ) : Character.toUpperCase( nCodePoint ) ) );

        return sbSwapped.toString( );
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updatePassword( DatabaseUser databaseUser, IPassword newPassword, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_UPDATE_PASSWORD, plugin ) )
        {
            daoUtil.setString( 1, newPassword.getStorableRepresentation( ) );
            daoUtil.setTimestamp( 2, databaseUser.getPasswordMaxValidDate( ) );
            daoUtil.setInt( 3, databaseUser.getUserId( ) );

            daoUtil.executeUpdate( );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateResetPassword( DatabaseUser databaseUser, boolean bNewValue, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_UPDATE_RESET_PASSWORD, plugin ) )
        {
            daoUtil.setBoolean( 1, bNewValue );
            daoUtil.setInt( 2, databaseUser.getUserId( ) );

            daoUtil.executeUpdate( );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<DatabaseUser> selectDatabaseUserList( Plugin plugin )
    {
        Collection<DatabaseUser> listDatabaseUsers = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECTALL, plugin ) )
        {
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                DatabaseUser databaseUser = _databaseUserFactory.newDatabaseUser( );
                databaseUser.setUserId( daoUtil.getInt( 1 ) );
                databaseUser.setLogin( daoUtil.getString( 2 ) );
                databaseUser.setLastName( daoUtil.getString( 3 ) );
                databaseUser.setFirstName( daoUtil.getString( 4 ) );
                databaseUser.setEmail( daoUtil.getString( 5 ) );
                databaseUser.setStatus( daoUtil.getInt( 6 ) );

                long accountTime = daoUtil.getLong( 7 );

                if ( accountTime > 0 )
                {
                    databaseUser.setAccountMaxValidDate( new Timestamp( accountTime ) );
                }

                databaseUser.setPasswordMaxValidDate( daoUtil.getTimestamp( 8 ) );
                listDatabaseUsers.add( databaseUser );
            }
        }
        return listDatabaseUsers;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<DatabaseUser> selectDatabaseUserListForLogin( String strLogin, Plugin plugin )
    {
        Collection<DatabaseUser> listDatabaseUsers = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECTALL_FOR_LOGIN, plugin ) )
        {
            daoUtil.setString( 1, strLogin );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                DatabaseUser databaseUser = _databaseUserFactory.newDatabaseUser( );
                databaseUser.setUserId( daoUtil.getInt( 1 ) );
                databaseUser.setLogin( daoUtil.getString( 2 ) );
                databaseUser.setLastName( daoUtil.getString( 3 ) );
                databaseUser.setFirstName( daoUtil.getString( 4 ) );
                databaseUser.setEmail( daoUtil.getString( 5 ) );
                databaseUser.setStatus( daoUtil.getInt( 6 ) );

                listDatabaseUsers.add( databaseUser );
            }
        }
        return listDatabaseUsers;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<DatabaseUser> selectDatabaseUserListForEmail( String strEmail, Plugin plugin )
    {
        Collection<DatabaseUser> listDatabaseUsers = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECTALL_FOR_EMAIL, plugin ) )
        {
            daoUtil.setString( 1, strEmail );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                DatabaseUser databaseUser = _databaseUserFactory.newDatabaseUser( );
                databaseUser.setUserId( daoUtil.getInt( 1 ) );
                databaseUser.setLogin( daoUtil.getString( 2 ) );
                databaseUser.setLastName( daoUtil.getString( 3 ) );
                databaseUser.setFirstName( daoUtil.getString( 4 ) );
                databaseUser.setEmail( daoUtil.getString( 5 ) );
                databaseUser.setStatus( daoUtil.getInt( 6 ) );

                listDatabaseUsers.add( databaseUser );
            }
        }
        return listDatabaseUsers;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public IPassword loadPassword( int nUserId, Plugin plugin )
    {
        IPassword password = _passwordFactory.getDummyPassword( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_CHECK_PASSWORD_FOR_USER_ID, plugin ) )
        {
            daoUtil.setInt( 1, nUserId );
            daoUtil.executeQuery( );
            if ( daoUtil.next( ) )
            {
                password = _passwordFactory.getPassword( daoUtil.getString( 1 ) );
            }
        }
        return password;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DatabaseUser> selectDatabaseUsersListByFilter( DatabaseUserFilter duFilter, Plugin plugin )
    {
        List<DatabaseUser> listFilteredUsers = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_USER_FROM_SEARCH, plugin ) )
        {
            daoUtil.setString( 1, PERCENT + duFilter.getLogin( ) + PERCENT );
            daoUtil.setString( 2, PERCENT + duFilter.getLastName( ) + PERCENT );
            daoUtil.setString( 3, PERCENT + duFilter.getFirstName( ) + PERCENT );
            daoUtil.setString( 4, PERCENT + duFilter.getEmail( ) + PERCENT );

            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                DatabaseUser filteredUser = _databaseUserFactory.newDatabaseUser( );
                filteredUser.setUserId( daoUtil.getInt( 1 ) );
                filteredUser.setLogin( daoUtil.getString( 2 ) );
                filteredUser.setLastName( daoUtil.getString( 3 ) );
                filteredUser.setFirstName( daoUtil.getString( 4 ) );
                filteredUser.setEmail( daoUtil.getString( 5 ) );
                filteredUser.setStatus( daoUtil.getInt( 6 ) );
                listFilteredUsers.add( filteredUser );
            }
        }
        return listFilteredUsers;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<IPassword> selectUserPasswordHistory( int nUserID, Plugin plugin )
    {
        List<IPassword> listPasswordHistory = new ArrayList<>( );

        try ( DAOUtil daoUtil = new DAOUtil( SQL_SELECT_USER_PASSWORD_HISTORY, plugin ) )
        {
            daoUtil.setInt( 1, nUserID );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                listPasswordHistory.add( _passwordFactory.getPassword( daoUtil.getString( 1 ) ) );
            }
        }
        return listPasswordHistory;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int countUserPasswordHistoryFromDate( Timestamp minDate, int nUserId, Plugin plugin )
    {
        int nNbRes = 0;

        try ( DAOUtil daoUtil = new DAOUtil( SQL_COUNT_USER_PASSWORD_HISTORY, plugin ) )
        {
            daoUtil.setInt( 1, nUserId );
            daoUtil.setTimestamp( 2, minDate );
            daoUtil.executeQuery( );

            if ( daoUtil.next( ) )
            {
                nNbRes = daoUtil.getInt( 1 );
            }
        }
        return nNbRes;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void insertNewPasswordInHistory( IPassword password, int nUserId, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_INSERT_PASSWORD_HISTORY, plugin ) )
        {
            daoUtil.setInt( 1, nUserId );
            daoUtil.setString( 2, password.getStorableRepresentation( ) );

            daoUtil.executeUpdate( );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeAllPasswordHistoryForUser( int nUserId, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_DELETE_PASSWORD_HISTORY, plugin ) )
        {
            daoUtil.setInt( 1, nUserId );
            daoUtil.executeUpdate( );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Integer> findAllExpiredUserId( Plugin plugin )
    {
        List<Integer> listIdExpiredUser = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_EXPIRED_USER_ID, plugin ) )
        {
            daoUtil.setInt( 1, DatabaseUser.STATUS_EXPIRED );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                listIdExpiredUser.add( daoUtil.getInt( 1 ) );
            }
        }
        return listIdExpiredUser;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Integer> getIdUsersWithExpiredLifeTimeList( Timestamp currentTimestamp, Plugin plugin )
    {
        List<Integer> listIdExpiredUser = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_EXPIRED_LIFE_TIME_USER_ID, plugin ) )
        {
            daoUtil.setLong( 1, currentTimestamp.getTime( ) );
            daoUtil.setInt( 2, DatabaseUser.STATUS_EXPIRED );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                listIdExpiredUser.add( daoUtil.getInt( 1 ) );
            }
        }
        return listIdExpiredUser;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Integer> getIdUsersToSendFirstAlert( Timestamp alertMaxDate, Plugin plugin )
    {
        List<Integer> listIdUserFirstAlertlist = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_USER_ID_FIRST_ALERT, plugin ) )
        {
            daoUtil.setInt( 1, DatabaseUser.STATUS_EXPIRED );
            daoUtil.setLong( 2, alertMaxDate.getTime( ) );

            daoUtil.executeQuery( );
            while ( daoUtil.next( ) )
            {
                listIdUserFirstAlertlist.add( daoUtil.getInt( 1 ) );
            }
        }
        return listIdUserFirstAlertlist;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Integer> getIdUsersToSendOtherAlert( Timestamp alertMaxDate, Timestamp timeBetweenAlerts, int maxNumberAlerts, Plugin plugin )
    {
        List<Integer> listIdUserFirstAlert = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_USER_ID_OTHER_ALERT, plugin ) )
        {
            daoUtil.setInt( 1, maxNumberAlerts );
            daoUtil.setInt( 2, DatabaseUser.STATUS_EXPIRED );
            daoUtil.setLong( 3, timeBetweenAlerts.getTime( ) );
            daoUtil.setLong( 4, alertMaxDate.getTime( ) );

            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                listIdUserFirstAlert.add( daoUtil.getInt( 1 ) );
            }
        }
        return listIdUserFirstAlert;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Integer> getIdUsersWithExpiredPasswordsList( Timestamp currentTimestamp, Plugin plugin )
    {
        List<Integer> idUserPasswordExpiredlist = new ArrayList<>( );
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_USER_ID_PASSWORD_EXPIRED, plugin ) )
        {
            daoUtil.setTimestamp( 1, currentTimestamp );
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                idUserPasswordExpiredlist.add( daoUtil.getInt( 1 ) );
            }
        }
        return idUserPasswordExpiredlist;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateUserStatus( List<Integer> listIdUser, int nNewStatus, Plugin plugin )
    {
        if ( CollectionUtils.isNotEmpty( listIdUser ) )
        {
            StringBuilder sbSQL = new StringBuilder( );
            sbSQL.append( SQL_QUERY_UPDATE_STATUS );

            for ( int i = 0; i < listIdUser.size( ); i++ )
            {
                if ( i > 0 )
                {
                    sbSQL.append( CONSTANT_COMMA );
                }

                sbSQL.append( listIdUser.get( i ) );
            }

            sbSQL.append( CONSTANT_CLOSE_PARENTHESIS );

            try ( DAOUtil daoUtil = new DAOUtil( sbSQL.toString( ), plugin ) )
            {
                daoUtil.setInt( 1, nNewStatus );
                daoUtil.executeUpdate( );
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateNbAlert( List<Integer> listIdUser, Plugin plugin )
    {
        if ( CollectionUtils.isNotEmpty( listIdUser ) )
        {
            StringBuilder sbSQL = new StringBuilder( );
            sbSQL.append( SQL_QUERY_UPDATE_NB_ALERT );

            for ( int i = 0; i < listIdUser.size( ); i++ )
            {
                if ( i > 0 )
                {
                    sbSQL.append( CONSTANT_COMMA );
                }

                sbSQL.append( listIdUser.get( i ) );
            }

            sbSQL.append( CONSTANT_CLOSE_PARENTHESIS );

            try ( DAOUtil daoUtil = new DAOUtil( sbSQL.toString( ), plugin ) )
            {
                daoUtil.executeUpdate( );
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateChangePassword( List<Integer> listIdUser, Plugin plugin )
    {
        if ( CollectionUtils.isNotEmpty( listIdUser ) )
        {
            StringBuilder sbSQL = new StringBuilder( );
            sbSQL.append( SQL_QUERY_UPDATE_RESET_PASSWORD_LIST_ID );

            for ( int i = 0; i < listIdUser.size( ); i++ )
            {
                if ( i > 0 )
                {
                    sbSQL.append( CONSTANT_COMMA );
                }

                sbSQL.append( listIdUser.get( i ) );
            }

            sbSQL.append( CONSTANT_CLOSE_PARENTHESIS );

            try ( DAOUtil daoUtil = new DAOUtil( sbSQL.toString( ), plugin ) )
            {
                daoUtil.executeUpdate( );
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateUserExpirationDate( int nIdUser, Timestamp newExpirationDate, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_UPDATE_REACTIVATE_ACCOUNT, plugin ) )
        {
            if ( newExpirationDate == null )
            {
                daoUtil.setLongNull( 1 );
            }
            else
            {
                daoUtil.setLong( 1, newExpirationDate.getTime( ) );
            }

            daoUtil.setInt( 2, nIdUser );

            daoUtil.executeUpdate( );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getNbAccountLifeTimeNotification( int nIdUser, Plugin plugin )
    {
        int nRes = 0;
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_SELECT_NB_ALERT_SENT, plugin ) )
        {
            daoUtil.setInt( 1, nIdUser );
            daoUtil.executeQuery( );

            if ( daoUtil.next( ) )
            {
                nRes = daoUtil.getInt( 1 );
            }
        }
        return nRes;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateUserLastLoginDate( int nUserId, Timestamp dateLastLogin, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( SQL_QUERY_UPDATE_LAST_LOGGIN_DATE, plugin ) )
        {
            daoUtil.setTimestamp( 1, dateLastLogin );
            daoUtil.setInt( 2, nUserId );
            daoUtil.executeUpdate( );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DatabaseUser> loadUsersByIds( List<Integer> userIds, Plugin plugin )
    {
        List<DatabaseUser> listUsers = new ArrayList<>( );

        if ( CollectionUtils.isEmpty( userIds ) )
        {
            return listUsers;
        }

        StringBuilder sbSQL = new StringBuilder( );
        sbSQL.append( SQL_QUERY_SELECT_BY_IDS );

        for ( int i = 0; i < userIds.size( ); i++ )
        {
            if ( i > 0 )
            {
                sbSQL.append( CONSTANT_COMMA );
            }

            sbSQL.append( userIds.get( i ) );
        }

        sbSQL.append( CONSTANT_CLOSE_PARENTHESIS );

        try ( DAOUtil daoUtil = new DAOUtil( sbSQL.toString( ), plugin ) )
        {
            daoUtil.executeQuery( );

            while ( daoUtil.next( ) )
            {
                DatabaseUser databaseUser = _databaseUserFactory.newDatabaseUser( );
                databaseUser.setUserId( daoUtil.getInt( 1 ) );
                databaseUser.setLogin( daoUtil.getString( 2 ) );
                databaseUser.setLastName( daoUtil.getString( 3 ) );
                databaseUser.setFirstName( daoUtil.getString( 4 ) );
                databaseUser.setEmail( daoUtil.getString( 5 ) );
                databaseUser.setStatus( daoUtil.getInt( 6 ) );

                long accountTime = daoUtil.getLong( 7 );

                if ( accountTime > 0 )
                {
                    databaseUser.setAccountMaxValidDate( new Timestamp( accountTime ) );
                }

                listUsers.add( databaseUser );
            }
        }

        return listUsers;
    }
}
