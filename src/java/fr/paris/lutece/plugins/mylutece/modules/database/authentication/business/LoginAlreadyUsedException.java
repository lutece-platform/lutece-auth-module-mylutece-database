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
package fr.paris.lutece.plugins.mylutece.modules.database.authentication.business;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;

/**
 * Thrown when the database refuses to store a user because its login is already used by another user (unique constraint on the login): two creations
 * with the same login made at the same time both pass the check of the free login, the database keeps one of them
 */
public class LoginAlreadyUsedException extends RuntimeException
{
    private static final long serialVersionUID = 6170219395385066181L;
    private static final String SQL_STATE_CLASS_INTEGRITY_CONSTRAINT_VIOLATION = "23";
    private static final int MAX_CAUSE_DEPTH = 20;

    /**
     * Constructor, for a violation reported by DAOUtil.executeUpdateUnlessConstraintViolation (no error to carry)
     */
    public LoginAlreadyUsedException( )
    {
        super( "The login is already used by another user" );
    }

    /**
     * Constructor
     *
     * @param cause
     *            the error of the database
     */
    public LoginAlreadyUsedException( Throwable cause )
    {
        super( "The login is already used by another user", cause );
    }

    /**
     * Tells whether an error of the database is an integrity constraint violation, in a portable way: the SQL standard SQLState class 23 (MariaDB,
     * MySQL, PostgreSQL, HSQLDB) of the error or of one of its causes
     *
     * @param e
     *            the error
     * @return true for an integrity constraint violation
     */
    public static boolean isIntegrityConstraintViolation( Throwable e )
    {
        Throwable cause = e;
        int nDepth = 0;

        while ( ( cause != null ) && ( nDepth++ < MAX_CAUSE_DEPTH ) )
        {
            if ( cause instanceof SQLIntegrityConstraintViolationException )
            {
                return true;
            }

            if ( cause instanceof SQLException )
            {
                String strSqlState = ( (SQLException) cause ).getSQLState( );

                if ( ( strSqlState != null ) && strSqlState.startsWith( SQL_STATE_CLASS_INTEGRITY_CONSTRAINT_VIOLATION ) )
                {
                    return true;
                }
            }

            cause = cause.getCause( );
        }

        return false;
    }
}
