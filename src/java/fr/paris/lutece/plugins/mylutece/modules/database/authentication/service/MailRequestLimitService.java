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
package fr.paris.lutece.plugins.mylutece.modules.database.authentication.service;

import fr.paris.lutece.portal.service.security.SecurityRefusalLog;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.util.HexFormat;
import java.util.Locale;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.mailrequest.IMailRequestDAO;
import fr.paris.lutece.portal.service.plugin.Plugin;
import fr.paris.lutece.portal.service.plugin.PluginService;
import fr.paris.lutece.portal.service.util.AppException;
import fr.paris.lutece.util.http.SecurityUtil;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Limits the number of mails sent by the lost password and lost login pages, per e-mail address and per client address, within an interval. The
 * requests are stored in the database, so that the limit holds for all the instances of the site. Only hashes of the e-mail and of the client address
 * are stored, and the records older than the interval are removed.
 */
@ApplicationScoped
public class MailRequestLimitService
{
    private static final String PREFIX_EMAIL = "email:";
    private static final String PREFIX_IP = "ip:";
    private static final String ALGORITHM = "SHA-256";
    private static final long MILLISECONDS_PER_MINUTE = 60_000L;

    @Inject
    private IMailRequestDAO _dao;

    @Inject
    @ConfigProperty( name = "mylutece-database.mailRequests.maxPerEmail", defaultValue = "3" )
    private int _nMaxPerEmail;

    @Inject
    @ConfigProperty( name = "mylutece-database.mailRequests.maxPerIp", defaultValue = "10" )
    private int _nMaxPerIp;

    @Inject
    @ConfigProperty( name = "mylutece-database.mailRequests.intervalMinutes", defaultValue = "60" )
    private int _nIntervalMinutes;

    /**
     * Records a request of the lost password or lost login pages, unless the e-mail or the client address has reached its maximum number of requests
     * within the interval. A maximum of 0 (or less) disables the matching limit.
     * 
     * @param strEmail
     *            the e-mail given in the form
     * @param request
     *            the HTTP request
     * @return true if a mail may be sent, false if a limit is reached (nothing is recorded then)
     */
    public boolean registerRequest( String strEmail, HttpServletRequest request )
    {
        if ( ( _nIntervalMinutes <= 0 ) || ( ( _nMaxPerEmail <= 0 ) && ( _nMaxPerIp <= 0 ) ) )
        {
            return true;
        }

        Plugin plugin = PluginService.getPlugin( DatabasePlugin.PLUGIN_NAME );
        long lNow = System.currentTimeMillis( );
        Timestamp dateBegin = new Timestamp( lNow - ( _nIntervalMinutes * MILLISECONDS_PER_MINUTE ) );
        _dao.deleteBefore( dateBegin, plugin );

        String strEmailSubject = hash( PREFIX_EMAIL + ( ( strEmail == null ) ? "" : strEmail.trim( ).toLowerCase( Locale.ROOT ) ) );
        String strIpSubject = hash( PREFIX_IP + SecurityUtil.getRealIp( request ) );

        if ( ( ( _nMaxPerEmail > 0 ) && ( _dao.countSince( strEmailSubject, dateBegin, plugin ) >= _nMaxPerEmail ) )
                || ( ( _nMaxPerIp > 0 ) && ( _dao.countSince( strIpSubject, dateBegin, plugin ) >= _nMaxPerIp ) ) )
        {
            // the visitor sees the same page as for a request that is served
            SecurityRefusalLog.log( SecurityRefusalLog.EVENT_LIMIT_REACHED, SecurityRefusalLog.REASON_TOO_MANY_REQUESTS, null, request, "lost_password_or_login" );
            return false;
        }

        Timestamp dateRequest = new Timestamp( lNow );
        _dao.insert( strEmailSubject, dateRequest, plugin );
        _dao.insert( strIpSubject, dateRequest, plugin );

        return true;
    }

    /**
     * Hashes a value, so that no e-mail or client address is stored as such
     * 
     * @param strValue
     *            the value
     * @return the hexadecimal SHA-256 hash of the value
     */
    private static String hash( String strValue )
    {
        try
        {
            MessageDigest digest = MessageDigest.getInstance( ALGORITHM );

            return HexFormat.of( ).formatHex( digest.digest( strValue.getBytes( StandardCharsets.UTF_8 ) ) );
        }
        catch( NoSuchAlgorithmException e )
        {
            throw new AppException( e.getMessage( ), e );
        }
    }
}
