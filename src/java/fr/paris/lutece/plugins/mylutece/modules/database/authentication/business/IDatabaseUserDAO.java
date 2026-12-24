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

import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.util.password.IPassword;

import java.sql.Timestamp;

import java.util.Collection;
import java.util.List;

/**
 *
 * @author Etienne
 */
public interface IDatabaseUserDAO
{
    /**
     * Insert a new record in the table.
     *
     * @param databaseUser
     *            The databaseUser object
     * @param password
     *            The user password
     * @param plugin
     *            The Plugin using this data access service
     */
    void insert( DatabaseUser databaseUser, IPassword password, Plugin plugin ) throws LoginAlreadyUsedException;

    /**
     * Load the data of DatabaseUser from the table
     *
     * @param nDatabaseUserId
     *            The identifier of databaseUser
     * @param plugin
     *            The Plugin using this data access service
     * @return the instance of the DatabaseUser
     */
    DatabaseUser load( int nDatabaseUserId, Plugin plugin );

    /**
     * Delete a record from the table
     * 
     * @param databaseUser
     *            The databaseUser object
     * @param plugin
     *            The Plugin using this data access service
     */
    void delete( DatabaseUser databaseUser, Plugin plugin );

    /**
     * Update the record in the table
     * 
     * @param databaseUser
     *            The reference of databaseUser
     * @param plugin
     *            The Plugin using this data access service
     */
    void store( DatabaseUser databaseUser, Plugin plugin ) throws LoginAlreadyUsedException;

    /**
     * Update the record in the table
     * 
     * @param databaseUser
     *            The reference of databaseUser
     * @param newPassword
     *            The new password to store
     * @param plugin
     *            The Plugin using this data access service
     */
    void updatePassword( DatabaseUser databaseUser, IPassword newPassword, Plugin plugin );

    /**
     * Update the record in the table
     * 
     * @param databaseUser
     *            The reference of databaseUser
     * @param bNewValue
     *            The new value of the resetPassword attribute
     * @param plugin
     *            The Plugin using this data access service
     */
    void updateResetPassword( DatabaseUser databaseUser, boolean bNewValue, Plugin plugin );

    /**
     * Load the list of databaseUsers
     * 
     * @param plugin
     *            The Plugin using this data access service
     * @return The Collection of the databaseUsers
     */
    Collection<DatabaseUser> selectDatabaseUserList( Plugin plugin );

    /**
     * Load the list of DatabaseUsers for a login
     * 
     * @param strLogin
     *            The login of DatabaseUser
     * @param plugin
     *            The Plugin using this data access service
     * @return The Collection of the DatabaseUsers
     */
    Collection<DatabaseUser> selectDatabaseUserListForLogin( String strLogin, Plugin plugin );

    /**
     * Load the list of DatabaseUsers for a email
     * 
     * @param strEmail
     *            The email of DatabaseUser
     * @param plugin
     *            The Plugin using this data access service
     * @return The Collection of the DatabaseUsers
     */
    Collection<DatabaseUser> selectDatabaseUserListForEmail( String strEmail, Plugin plugin );

    /**
     * load the password for a DatabaseUser
     *
     * @param nUserId
     *            The identifier of the user
     * @param plugin
     *            The Plugin using this data access service
     * @return the stored password of the user, or a dummy password if no user has this identifier
     */
    IPassword loadPassword( int nUserId, Plugin plugin );

    /**
     * Load the list of DatabaseUsers by a filter
     * 
     * @param duFilter
     *            filter
     * @param plugin
     *            Plugin
     * @return a list of DatabaseUser
     */
    List<DatabaseUser> selectDatabaseUsersListByFilter( DatabaseUserFilter duFilter, Plugin plugin );


    /**
     * Gets the history of password of the given user
     * 
     * @param nUserID
     *            Id of the user
     * @param plugin
     *            The plugin
     * @return The collection of recent passwords used by the user.
     */
    List<IPassword> selectUserPasswordHistory( int nUserID, Plugin plugin );

    /**
     * Get the number of password change done by a user since the given date.
     * 
     * @param minDate
     *            Minimum date to consider.
     * @param nUserId
     *            Id of the user
     * @param plugin
     *            The plugin
     * @return The number of password change done by the user since the given date.
     */
    int countUserPasswordHistoryFromDate( Timestamp minDate, int nUserId, Plugin plugin );

    /**
     * Log a password change in the password history
     * 
     * @param password
     *            New password of the user
     * @param nUserId
     *            Id of the user
     * @param plugin
     *            The plugin
     */
    void insertNewPasswordInHistory( IPassword password, int nUserId, Plugin plugin );

    /**
     * Remove every password saved in the password history for a user.
     * 
     * @param nUserId
     *            Id of the user
     * @param plugin
     *            The plugin
     */
    void removeAllPasswordHistoryForUser( int nUserId, Plugin plugin );

    /**
     * Get the list of id of user with the expired status.
     * 
     * @param plugin
     *            The plugin
     * @return The list of if of user with the expired status.
     */
    List<Integer> findAllExpiredUserId( Plugin plugin );

    /**
     * Get the list of id of users that have an expired time life but not the expired status
     * 
     * @param currentTimestamp
     *            Timestamp describing the current time.
     * @param plugin
     *            The plugin
     * @return the list of id of users with expired time life
     */
    List<Integer> getIdUsersWithExpiredLifeTimeList( Timestamp currentTimestamp, Plugin plugin );

    /**
     * Get the list of id of users that need to receive their first alert
     * 
     * @param alertMaxDate
     *            The maximum date to send alerts.
     * @param plugin
     *            The plugin
     * @return the list of id of users that need to receive their first alert
     */
    List<Integer> getIdUsersToSendFirstAlert( Timestamp alertMaxDate, Plugin plugin );

    /**
     * Get the list of id of users that need to receive their first alert
     * 
     * @param alertMaxDate
     *            The maximum date to send alerts.
     * @param timeBetweenAlerts
     *            Timestamp describing the time between two alerts.
     * @param maxNumberAlerts
     *            Maximum number of alerts to send to a user
     * @param plugin
     *            The plugin
     * @return the list of id of users that need to receive their first alert
     */
    List<Integer> getIdUsersToSendOtherAlert( Timestamp alertMaxDate, Timestamp timeBetweenAlerts, int maxNumberAlerts, Plugin plugin );

    /**
     * Get the list of id of users that have an expired password but not the change password flag
     * 
     * @param currentTimestamp
     *            Timestamp describing the current time.
     * @param plugin
     *            The plugin
     * @return the list of id of users with expired passwords
     */
    List<Integer> getIdUsersWithExpiredPasswordsList( Timestamp currentTimestamp, Plugin plugin );

    /**
     * Update status of a list of user accounts
     * 
     * @param listIdUser
     *            List of user accounts to update
     * @param nNewStatus
     *            New status of the user
     * @param plugin
     *            The plugin
     */
    void updateUserStatus( List<Integer> listIdUser, int nNewStatus, Plugin plugin );

    /**
     * Increment the number of alert send to users by 1
     * 
     * @param listIdUser
     *            The list of users to update
     * @param plugin
     *            The plugin
     */
    void updateNbAlert( List<Integer> listIdUser, Plugin plugin );

    /**
     * Set the "change password" flag of users to true
     * 
     * @param listIdUser
     *            The list of users to update
     * @param plugin
     *            The plugin
     */
    void updateChangePassword( List<Integer> listIdUser, Plugin plugin );

    /**
     * Update the user expiration date with the new values. Also update his alert account to 0
     * 
     * @param nIdUser
     *            Id of the user to update
     * @param newExpirationDate
     *            Id of the user to update
     * @param plugin
     *            The plugin
     */
    void updateUserExpirationDate( int nIdUser, Timestamp newExpirationDate, Plugin plugin );

    /**
     * Get the number of notification send to a user to warn him about the expiration of his account
     * 
     * @param nIdUser
     *            Id of the user
     * @param plugin
     *            The plugin
     * @return The number of notification send to the user
     */
    int getNbAccountLifeTimeNotification( int nIdUser, Plugin plugin );

    /**
     * Update a user last login date
     *
     * @param nUserId
     *            the identifier of the user to update
     * @param dateLastLogin
     *            date of the last login of the user
     * @param plugin
     *            The plugin
     */
    void updateUserLastLoginDate( int nUserId, Timestamp dateLastLogin, Plugin plugin );

    /**
     * Load multiple users by their IDs
     *
     * @param userIds
     *            The list of user IDs
     * @param plugin
     *            The plugin
     * @return The list of DatabaseUsers found
     */
    List<DatabaseUser> loadUsersByIds( List<Integer> userIds, Plugin plugin );

    /**
     * Tells whether the table of the users has a unique index on the login only (the unique constraint added by the installation or the upgrade
     * scripts)
     *
     * @param plugin
     *            The plugin
     * @return true if the database refuses two users with the same login
     */
    boolean hasLoginUniqueConstraint( Plugin plugin );

    /**
     * Find the users whose login is also the login of another user, the logins being compared without case
     *
     * @param plugin
     *            The plugin
     * @return the identifiers of these users, one list per shared login, each sorted; the logins are not returned
     */
    List<List<Integer>> findDuplicatedLoginUserIds( Plugin plugin );

    /**
     * Tell whether the database compares the logins without case: the first (or else the last) stored login, if it has letters, is looked up
     * with the case of each letter swapped
     *
     * @param plugin
     *            The plugin
     * @return true if the login is found with the case swapped, false if it is not, null if there is no login with a letter to check it
     */
    Boolean isLoginComparedWithoutCase( Plugin plugin );
}

