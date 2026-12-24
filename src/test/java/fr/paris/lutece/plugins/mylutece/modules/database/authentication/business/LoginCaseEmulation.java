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

import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.util.sql.DAOUtil;

/**
 * The databases of the sites compare the logins without case: the collation lutece_ci on PostgreSQL, the default _ci collations on
 * MariaDB/MySQL. The HSQLDB database of the tests compares them with case: the tests that need the behaviour of the sites give the column
 * the type VARCHAR_IGNORECASE (HSQLDB only), the unique constraint being dropped and added again around the change so that its index follows
 * the new comparison.
 */
public final class LoginCaseEmulation
{
    private static final String SQL_DROP_CONSTRAINT = "ALTER TABLE mylutece_database_user DROP CONSTRAINT uk_mylutece_database_user_login";
    private static final String SQL_ADD_CONSTRAINT = "ALTER TABLE mylutece_database_user ADD CONSTRAINT uk_mylutece_database_user_login UNIQUE ( login )";
    private static final String SQL_ALTER_LOGIN = "ALTER TABLE mylutece_database_user ALTER COLUMN login ";

    private LoginCaseEmulation( )
    {
    }

    /**
     * Compare the logins without case, as the databases of the sites do
     *
     * @param plugin
     *            the plugin
     */
    public static void compareWithoutCase( Plugin plugin )
    {
        alterLoginType( "VARCHAR_IGNORECASE(100)", plugin );
    }

    /**
     * Compare the logins with case, as a PostgreSQL column not converted yet or a MariaDB column with a _bin collation does
     *
     * @param plugin
     *            the plugin
     */
    public static void compareWithCase( Plugin plugin )
    {
        alterLoginType( "VARCHAR(100)", plugin );
    }

    private static void alterLoginType( String strType, Plugin plugin )
    {
        boolean bConstraint = DatabaseUserHome.hasLoginUniqueConstraint( plugin );

        if ( bConstraint )
        {
            execute( SQL_DROP_CONSTRAINT, plugin );
        }

        execute( SQL_ALTER_LOGIN + strType, plugin );

        if ( bConstraint )
        {
            execute( SQL_ADD_CONSTRAINT, plugin );
        }
    }

    /**
     * Execute a statement
     *
     * @param strSql
     *            the statement
     * @param plugin
     *            the plugin
     */
    public static void execute( String strSql, Plugin plugin )
    {
        try ( DAOUtil daoUtil = new DAOUtil( strSql, plugin ) )
        {
            daoUtil.executeUpdate( );
        }
    }
}
