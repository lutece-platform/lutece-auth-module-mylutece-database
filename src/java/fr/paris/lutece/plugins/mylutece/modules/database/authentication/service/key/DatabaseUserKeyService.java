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
package fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.key;

import java.sql.Timestamp;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.key.DatabaseUserKey;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.key.DatabaseUserKeyHome;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.util.DatabaseUtils;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.web.MyLuteceDatabaseApp;
import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.util.url.UrlItem;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

/**
 *
 * DatabaseUserKeyService
 *
 */
@ApplicationScoped
@Named( "mylutece-database.databaseUserKeyService" )
public class DatabaseUserKeyService
{

    // CONSTANTS
    private static final String SLASH = "/";

    // PARAMETERS
    private static final String PARAMETER_KEY = "key";

    // JSP
    private static final String JSP_VALIDATE_ACCOUNT = "jsp/site/Portal.jsp?page=mylutecedatabase&view=validateAccount";

    // CONFIGURATION
    private static final String PROPERTY_REINIT_KEY_VALIDITY = "mylutece-database.reinitPassword.keyValidityMinutes";
    private static final int DEFAULT_REINIT_KEY_VALIDITY = 60;
    private static final long MILLISECONDS_PER_MINUTE = 60_000L;

    @Inject
    @ConfigProperty( name = PROPERTY_REINIT_KEY_VALIDITY, defaultValue = "60" )
    private int _nReinitKeyValidityMinutes;

    // CRUD

    /**
     * Create a new user key from a given user id
     * 
     * @param nUserId
     *            the id user
     * @return the key
     */
    public DatabaseUserKey create( int nUserId )
    {
        // Only the last key of a user is valid: a new request makes the links of the former mails unusable
        DatabaseUserKeyHome.removeByIdUser( nUserId );

        DatabaseUserKey userKey = new DatabaseUserKey( );
        userKey.setUserId( nUserId );
        userKey.setKey( DatabaseUtils.generateNewKey( ) );
        userKey.setDateCreation( new Timestamp( System.currentTimeMillis( ) ) );
        DatabaseUserKeyHome.create( userKey );

        return userKey;
    }

    /**
     * Find the key
     * 
     * @param strKey
     *            the key
     * @return the key
     */
    public DatabaseUserKey findByPrimaryKey( String strKey )
    {
        return DatabaseUserKeyHome.findByPrimaryKey( strKey );
    }

    /**
     * Get a key of a user by his login
     * 
     * @param strLogin
     *            The login of the user
     * @return A key associated to the user
     */
    public DatabaseUserKey findKeyByLogin( String strLogin )
    {
        return DatabaseUserKeyHome.findKeyByLogin( strLogin );
    }

    /**
     * Find a key that can still be used to choose a new password: a key older than the validity (property
     * mylutece-database.reinitPassword.keyValidityMinutes, 60 minutes by default) is removed and not returned
     * 
     * @param strKey
     *            the key
     * @return the key, or null if the key is unknown or expired
     */
    public DatabaseUserKey findValidReinitKey( String strKey )
    {
        return checkReinitKey( DatabaseUserKeyHome.findByPrimaryKey( strKey ) );
    }

    /**
     * Find the key of a user that can still be used to choose a new password: an expired key is removed and not returned
     * 
     * @param strLogin
     *            The login of the user
     * @return the key, or null if the user has no key or an expired one
     */
    public DatabaseUserKey findValidReinitKeyByLogin( String strLogin )
    {
        return checkReinitKey( DatabaseUserKeyHome.findKeyByLogin( strLogin ) );
    }

    /**
     * Tells whether a key is older than the validity of the reinit keys
     * 
     * @param userKey
     *            the key
     * @return true if the key has no creation date or is older than the validity
     */
    public boolean isExpired( DatabaseUserKey userKey )
    {
        if ( userKey.getDateCreation( ) == null )
        {
            return true;
        }

        int nValidityMinutes = ( _nReinitKeyValidityMinutes > 0 ) ? _nReinitKeyValidityMinutes : DEFAULT_REINIT_KEY_VALIDITY;

        return System.currentTimeMillis( ) >= userKey.getDateCreation( ).getTime( ) + ( nValidityMinutes * MILLISECONDS_PER_MINUTE );
    }

    /**
     * Removes an expired key
     * 
     * @param userKey
     *            the key, or null
     * @return the key if it is still valid, null otherwise
     */
    private DatabaseUserKey checkReinitKey( DatabaseUserKey userKey )
    {
        if ( ( userKey != null ) && isExpired( userKey ) )
        {
            DatabaseUserKeyHome.remove( userKey.getKey( ) );

            return null;
        }

        return userKey;
    }

    /**
     * Remove a key
     * 
     * @param strKey
     *            the key
     */
    public void remove( String strKey )
    {
        DatabaseUserKeyHome.remove( strKey );
    }

    /**
     * Remove a key from a given id user
     * 
     * @param nUserId
     *            the id user
     */
    public void removeByIdUser( int nUserId )
    {
        DatabaseUserKeyHome.removeByIdUser( nUserId );
    }

    // GET

    /**
     * Build the validation url
     * 
     * @param strKey
     *            the key
     * @param request
     *            the HTTP request
     * @return the validation url, or null when no trusted base url is configured
     */
    public String getValidationUrl( String strKey, HttpServletRequest request )
    {
        // From the configuration only, never from the host of the request (chosen by the client): the link carries the key
        String strBaseUrl = AppPathService.getTrustedBaseUrl( request );

        if ( strBaseUrl == null )
        {
            return null;
        }

        StringBuilder sbBaseUrl = new StringBuilder( strBaseUrl );

        if ( ( sbBaseUrl.length( ) > 0 ) && !sbBaseUrl.toString( ).endsWith( SLASH ) )
        {
            sbBaseUrl.append( SLASH );
        }

        sbBaseUrl.append( JSP_VALIDATE_ACCOUNT );

        UrlItem url = new UrlItem( sbBaseUrl.toString( ) );
        url.addParameter( PARAMETER_KEY, strKey );

        return url.getUrl( );
    }

    /**
     * Get reinit url
     * 
     * @param strKey
     *            the key
     * @param request
     *            the HTTP request
     * @return the url
     */
    public String getReinitUrl( String strKey, HttpServletRequest request )
    {
        // From the configuration only, never from the host of the request (chosen by the client): the link carries the key
        String strBaseUrl = AppPathService.getTrustedBaseUrl( request );

        if ( strBaseUrl == null )
        {
            return null;
        }

        StringBuilder sbBaseUrl = new StringBuilder( strBaseUrl );

        if ( ( sbBaseUrl.length( ) > 0 ) && !sbBaseUrl.toString( ).endsWith( SLASH ) )
        {
            sbBaseUrl.append( SLASH );
        }

        sbBaseUrl.append( MyLuteceDatabaseApp.getReinitPageUrl( ) );

        UrlItem url = new UrlItem( sbBaseUrl.toString( ) );
        url.addParameter( PARAMETER_KEY, strKey );

        return url.getUrl( );
    }
}
