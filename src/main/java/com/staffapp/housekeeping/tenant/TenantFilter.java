package com.staffapp.housekeeping.tenant;

import com.staffapp.housekeeping.security.SecurityConfiguration;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the establishment selected in the front end from the {@value #ESTABLISHMENT_HEADER} header, checks that it
 * is the establishment of the authenticated user's token, and exposes it through {@link CurrentEstablishment} for the
 * rest of the request.
 * <p>
 * Runs after the Spring Security filter chain, so the token is already authenticated.
 */
@Component
public class TenantFilter extends OncePerRequestFilter {

    public static final String ESTABLISHMENT_HEADER = "X-ESTABLISHMENT-ID";

    private static final String NUMERIC_ID = "\\d{1,18}";

    private final JsonMapper jsonMapper;

    public TenantFilter(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var header = request.getHeader(ESTABLISHMENT_HEADER);
        if (header == null || !header.matches(NUMERIC_ID)) {
            reject(request, response, HttpStatus.BAD_REQUEST, "Missing or invalid " + ESTABLISHMENT_HEADER + " header");
            return;
        }
        if (!matchesTokenEstablishment(header)) {
            reject(request, response, HttpStatus.FORBIDDEN, "The establishment does not match the authenticated user");
            return;
        }
        CurrentEstablishment.set(Long.valueOf(header));
        try {
            chain.doFilter(request, response);
        } finally {
            CurrentEstablishment.clear();
        }
    }

    /**
     * Fails closed: without an authenticated JWT or an establishment claim, nothing matches.
     */
    private static boolean matchesTokenEstablishment(String establishmentId) {
        return SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken authentication
                && establishmentId.equals(
                        authentication.getToken().getClaimAsString(SecurityConfiguration.ESTABLISHMENT_CLAIM));
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String detail)
            throws IOException {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setInstance(URI.create(request.getRequestURI()));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), problem);
    }
}
