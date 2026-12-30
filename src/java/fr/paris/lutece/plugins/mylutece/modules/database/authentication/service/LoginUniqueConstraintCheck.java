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
import java.util.stream.Collectors;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.DatabaseUserHome;
import fr.paris.lutece.portal.service.plugin.Plugin;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Checks at startup that the database refuses two users with the same login and compares the logins without case. The unique constraint on the
 * login is added by the upgrade script only when no login is shared by several users (logins compared without case): while it is absent, an error
 * is logged at each start with the number of shared logins and the identifiers of the users concerned (never the logins). The shared logins are
 * never resolved automatically: an administrator decides which account to keep. The logins are compared without case by the collation of the
 * column: lutece_ci on PostgreSQL (given by the upgrade script once no two logins differ only by case), the default _ci collations on
 * MariaDB/MySQL; a database where the column compares with case (a _bin or _cs collation, or the PostgreSQL column not converted yet) is
 * reported too.
 */
public final class LoginUniqueConstraintCheck
{
    private static final Logger LOGGER = LogManager.getLogger( );
    /**
     * Private constructor
     */
    private LoginUniqueConstraintCheck( )
    {
    }

    static final String MESSAGE_LOGIN_COMPARED_WITH_CASE = "mylutece-database: the column mylutece_database_user.login compares the logins with their case "
            + "(a stored login is not found with the case of its letters changed), so a user must type the exact case of its login and two users can get "
            + "logins differing only by case. On PostgreSQL the upgrade script gives the column the collation lutece_ci (created by lutece-core) once no "
            + "two logins differ only by case; on MariaDB/MySQL the column needs a case-insensitive collation (_ci), not _bin or _cs.";

    /**
     * Checks the unique constraint on the login and the comparison of the logins without case, and logs an error if one of them is missing
     *
     * @param plugin
     *            the plugin
     * @return the logged message, or null if the constraint is present and the logins are compared without case (or no login has a letter to
     *         check it)
     */
    public static String check( Plugin plugin )
    {
        List<String> listProblems = new ArrayList<>( );

        if ( !DatabaseUserHome.hasLoginUniqueConstraint( plugin ) )
        {
            listProblems.add( buildMessage( DatabaseUserHome.findDuplicatedLoginUserIds( plugin ) ) );
        }

        if ( Boolean.FALSE.equals( DatabaseUserHome.isLoginComparedWithoutCase( plugin ) ) )
        {
            listProblems.add( MESSAGE_LOGIN_COMPARED_WITH_CASE );
        }

        if ( listProblems.isEmpty( ) )
        {
            return null;
        }

        String strMessage = String.join( " ", listProblems );
        LOGGER.error( strMessage );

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
            sbMessage.append( "No login is shared by several users: run the SQL of the release note of 7.1.1 to add the constraint (the upgrade script tries it once)." );
        }
        else
        {
            sbMessage.append( listGroups.size( ) )
                    .append( " login(s) shared by several users (logins compared without case), identifiers (mylutece_database_user_id) per shared login: " )
                    .append( listGroups.stream( ).map( List::toString ).collect( Collectors.joining( " " ) ) )
                    .append( ". Keep one user per login (delete or rename the others in the back office); then run the SQL of the "
                            + "release note of 7.1.1 to add the constraint (the upgrade script tries it once)." );
        }

        return sbMessage.toString( );
    }
}
