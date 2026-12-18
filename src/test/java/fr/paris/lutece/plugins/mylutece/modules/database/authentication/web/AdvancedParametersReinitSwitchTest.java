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
package fr.paris.lutece.plugins.mylutece.modules.database.authentication.web;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabasePlugin;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabaseResourceIdService;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.DatabaseService;
import fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.parameter.IDatabaseUserParameterService;
import fr.paris.lutece.plugins.mylutece.util.SecurityUtils;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.rbac.RBACHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.rbac.RBACRoleHome;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.sql.DAOUtil;
import jakarta.inject.Inject;

/**
 * The advanced parameters no longer show the switch "force the password change after a reset", which has had no effect since the lost password
 * page sends only a reset link
 */
public class AdvancedParametersReinitSwitchTest extends LuteceTestCase
{
    private static final String TEMPLATE = "webapp/WEB-INF/templates/admin/plugins/mylutece/modules/database/advanced_parameters.html";
    private static final String PARAMETER = "force_change_password_reinit";
    private static final String UPGRADE_SCRIPT = "src/sql/plugins/mylutece/modules/database/upgrade/update_db_mylutece_database-7.0.0-7.1.0.sql";
    private static final String UPGRADE_CHANGESET = "-- changeset mylutece-database:update_db_mylutece_database-7.0.0-7.1.0.sql-rev5.sql";
    private static final String INIT_SCRIPT = "src/sql/plugins/mylutece/modules/database/plugin/init_db_mylutece_database.sql";

    @Inject
    private DatabaseService _databaseService;

    @Inject
    private IDatabaseUserParameterService _userParamService;

    @Test
    public void testTheSwitchIsNotShown( ) throws Exception
    {
        String strTemplate = new String( Files.readAllBytes( Paths.get( TEMPLATE ) ), StandardCharsets.UTF_8 );

        assertFalse( strTemplate.contains( PARAMETER ), "the advanced parameters must not show the switch " + PARAMETER );
        assertFalse( strTemplate.contains( "labelForceChangePasswordReinit" ), "the label of the switch is no longer used" );
    }

    @Test
    public void testTheUpgradeRemovesTheStoredValueAndTheAdvancedParametersStillWork( ) throws Exception
    {
        Plugin plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        assertFalse( new String( Files.readAllBytes( Paths.get( INIT_SCRIPT ) ), StandardCharsets.UTF_8 ).contains( PARAMETER ),
                "a new site does not get the parameter" );

        // A site upgraded from 7.0.x has the row
        if ( _userParamService.findByKey( PARAMETER, plugin ) == null )
        {
            try ( DAOUtil daoUtil = new DAOUtil( "INSERT INTO mylutece_database_user_parameter VALUES ( ?, 'true' )", plugin ) )
            {
                daoUtil.setString( 1, PARAMETER );
                daoUtil.executeUpdate( );
            }
        }
        assertNotNull( _userParamService.findByKey( PARAMETER, plugin ) );

        runUpgradeChangeset( plugin );
        assertNull( _userParamService.findByKey( PARAMETER, plugin ), "the upgrade removes the stored value" );

        // The advanced parameters screen is built and saved without the row
        AdminUser adminUser = AdminUserHome.findUserByLogin( "admin" );
        assertNotNull( adminUser );
        String strRoleKey = giveRights( adminUser );
        try
        {
            Map<String, Object> model = _databaseService.getManageAdvancedParameters( adminUser );
            assertTrue( model.containsKey( "password_minimum_length" ), "the security parameters are in the model" );
            assertFalse( model.containsKey( PARAMETER ) );

            MockHttpServletRequest request = new MockHttpServletRequest( );
            request.addParameter( "password_minimum_length", String.valueOf( model.get( "password_minimum_length" ) ) );
            request.addParameter( PARAMETER, "true" );
            SecurityUtils.updateSecurityParameters( _userParamService, request, plugin );
            assertNull( _userParamService.findByKey( PARAMETER, plugin ), "saving the advanced parameters does not bring the value back" );
        }
        finally
        {
            AdminUserHome.removeRoleForUser( adminUser.getUserId( ), strRoleKey );
            RBACHome.removeForRoleKey( strRoleKey );
            RBACRoleHome.remove( strRoleKey );
        }
    }

    /**
     * Runs the statements of the upgrade changeset, as written in the script
     */
    private void runUpgradeChangeset( Plugin plugin ) throws Exception
    {
        String strScript = new String( Files.readAllBytes( Paths.get( UPGRADE_SCRIPT ) ), StandardCharsets.UTF_8 );
        int nStart = strScript.indexOf( UPGRADE_CHANGESET );
        assertTrue( nStart >= 0, "changeset not found" );
        int nCount = 0;
        for ( String strLine : strScript.substring( nStart ).split( "\\r?\\n" ) )
        {
            if ( strLine.startsWith( "-- changeset" ) && ( nCount > 0 ) )
            {
                break;
            }
            if ( strLine.startsWith( "DELETE " ) )
            {
                try ( DAOUtil daoUtil = new DAOUtil( strLine.substring( 0, strLine.lastIndexOf( ';' ) ), plugin ) )
                {
                    daoUtil.executeUpdate( );
                }
                nCount++;
            }
        }
        assertEquals( 1, nCount, "statements of the changeset" );
    }

    private String giveRights( AdminUser adminUser )
    {
        String strRoleKey = "junit" + UUID.randomUUID( ).toString( ).replace( "-", "" ).substring( 0, 12 );
        RBACRole role = new RBACRole( );
        role.setKey( strRoleKey );
        role.setDescription( strRoleKey );
        RBACRoleHome.create( role );
        RBAC rbac = new RBAC( );
        rbac.setRoleKey( strRoleKey );
        rbac.setResourceId( RBAC.WILDCARD_RESOURCES_ID );
        rbac.setResourceTypeKey( DatabaseResourceIdService.RESOURCE_TYPE );
        rbac.setPermissionKey( DatabaseResourceIdService.PERMISSION_MANAGE );
        RBACHome.create( rbac );
        AdminUserHome.createRoleForUser( adminUser.getUserId( ), strRoleKey );
        adminUser.setRoles( AdminUserHome.getRolesListForUser( adminUser.getUserId( ) ) );

        return strRoleKey;
    }
}
