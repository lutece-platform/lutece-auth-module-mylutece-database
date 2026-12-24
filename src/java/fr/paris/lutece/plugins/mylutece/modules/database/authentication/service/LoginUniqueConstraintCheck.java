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

import java.util.List;
import java.util.stream.Collectors;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUserHome;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.util.AppLogService;

/**
 * Checks at startup that the database refuses two users with the same login. The unique constraint on the login is added by the upgrade script only
 * when no login is shared by several users: while it is absent, an error is logged at each start with the number of shared logins and the identifiers
 * of the users concerned (never the logins). The shared logins are never resolved automatically: an administrator decides which account to keep.
 */
public final class LoginUniqueConstraintCheck
{
    /**
     * Private constructor
     */
    private LoginUniqueConstraintCheck( )
    {
    }

    /**
     * Checks the unique constraint on the login and logs an error if it is absent
     *
     * @param plugin
     *            the plugin
     * @return the logged message, or null if the constraint is present
     */
    public static String check( Plugin plugin )
    {
        if ( DatabaseUserHome.hasLoginUniqueConstraint( plugin ) )
        {
            return null;
        }

        String strMessage = buildMessage( DatabaseUserHome.findDuplicatedLoginUserIds( plugin ) );
        AppLogService.error( strMessage );

        return strMessage;
    }

    /**
     * Builds the message logged when the constraint is absent
     *
     * @param listGroups
     *            the identifiers of the users, one list per shared login
     * @return the message, which gives no login
     */
    static String buildMessage( List<List<Integer>> listGroups )
    {
        StringBuilder sbMessage = new StringBuilder( );
        sbMessage.append( "mylutece-database: the unique constraint uk_mylutece_database_user_login on mylutece_database_user.login is absent, " )
                .append( "so two users can be created with the same login. " );

        if ( listGroups.isEmpty( ) )
        {
            sbMessage.append( "No login is shared by several users: the upgrade script adds the constraint at the next start." );
        }
        else
        {
            sbMessage.append( listGroups.size( ) ).append( " login(s) shared by several users, identifiers (mylutece_database_user_id) per shared login: " )
                    .append( listGroups.stream( ).map( List::toString ).collect( Collectors.joining( " " ) ) )
                    .append( ". Keep one user per login (delete or rename the others in the back office); the upgrade script adds the constraint "
                            + "at the next start once no login is shared." );
        }

        return sbMessage.toString( );
    }
}
