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
package fr.paris.lutece.plugins.mylutece.modules.database.authentication.service.key;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.portal.service.util.AppPathService;
import fr.paris.lutece.portal.service.util.AppPropertiesService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.enterprise.inject.spi.CDI;

/**
 * The links of the account mails (password reset, account validation) carry a key: they are built from the configuration, never
 * from the host of the request, which the client chooses
 */
public class DatabaseUserKeyServiceUrlTest extends LuteceTestCase
{
    private static final String PROPERTY_BASE_URL = "lutece.base.url";
    private static final String PROPERTY_ALLOWED_HOSTS = "lutece.security.allowedHosts";
    private static final String FORGED_HOST = "forged.example.test";

    @AfterEach
    public void clearProperties( )
    {
        System.clearProperty( PROPERTY_BASE_URL );
        System.clearProperty( PROPERTY_ALLOWED_HOSTS );
    }

    private static MockHttpServletRequest forgedRequest( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", FORGED_HOST );
        // The base url kept in session comes from a request: it must not be used either
        request.getSession( true ).setAttribute( AppPathService.SESSION_BASE_URL, "http://" + FORGED_HOST + "/" );

        return request;
    }

    @Test
    public void testNoLinkFromTheRequestHost( )
    {
        assertNull( AppPropertiesService.getProperty( PROPERTY_BASE_URL ), "test written for a site without lutece.base.url" );
        DatabaseUserKeyService service = CDI.current( ).select( DatabaseUserKeyService.class ).get( );
        MockHttpServletRequest request = forgedRequest( );

        assertNull( service.getReinitUrl( "the-key", request ), "reset link built from the request host" );
        assertNull( service.getValidationUrl( "the-key", request ), "validation link built from the request host" );
    }

    @Test
    public void testLinksFromTheConfiguredBaseUrl( )
    {
        System.setProperty( PROPERTY_BASE_URL, "https://www.example.test/site" );
        DatabaseUserKeyService service = CDI.current( ).select( DatabaseUserKeyService.class ).get( );
        MockHttpServletRequest request = forgedRequest( );

        String strValidationUrl = service.getValidationUrl( "the-key", request );
        assertNotNull( (Object) strValidationUrl );
        assertTrue( strValidationUrl.startsWith( "https://www.example.test/site/" ) && strValidationUrl.contains( "key=the-key" ), strValidationUrl );

        String strReinitUrl = service.getReinitUrl( "the-key", request );
        assertNotNull( (Object) strReinitUrl );
        assertTrue( strReinitUrl.startsWith( "https://www.example.test/site/" ) && !strReinitUrl.contains( FORGED_HOST ), strReinitUrl );
    }

    @Test
    public void testLinksFromAnAllowedRequestHost( )
    {
        System.setProperty( PROPERTY_ALLOWED_HOSTS, "www.example.test" );
        DatabaseUserKeyService service = CDI.current( ).select( DatabaseUserKeyService.class ).get( );

        assertNull( service.getReinitUrl( "the-key", forgedRequest( ) ), "host not listed" );

        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", "www.example.test" );
        String strUrl = service.getReinitUrl( "the-key", request );
        assertNotNull( (Object) strUrl, "listed host" );
        assertTrue( strUrl.startsWith( "http://www.example.test" ), strUrl );
    }
}
