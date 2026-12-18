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
package fr.paris.lutece.plugins.mylutece.modules.database.authentication.business.mailrequest;

import java.sql.Timestamp;

import fr.paris.lutece.portal.service.plugin.Plugin;

/**
 * Records of the requests that send a mail from the lost password and lost login pages
 */
public interface IMailRequestDAO
{
    /**
     * Records a request
     * 
     * @param strSubject
     *            the subject the request is counted for (a hash of the e-mail or of the client address)
     * @param dateRequest
     *            the date of the request
     * @param plugin
     *            the plugin
     */
    void insert( String strSubject, Timestamp dateRequest, Plugin plugin );

    /**
     * Counts the requests of a subject since a date
     * 
     * @param strSubject
     *            the subject
     * @param dateBegin
     *            the date from which the requests are counted
     * @param plugin
     *            the plugin
     * @return the number of requests
     */
    int countSince( String strSubject, Timestamp dateBegin, Plugin plugin );

    /**
     * Removes the requests older than a date
     * 
     * @param dateLimit
     *            the date
     * @param plugin
     *            the plugin
     */
    void deleteBefore( Timestamp dateLimit, Plugin plugin );
}
