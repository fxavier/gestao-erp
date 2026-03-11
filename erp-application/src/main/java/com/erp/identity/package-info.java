/**
 * Identity Module - Authentication, Authorization, Users, Roles, and Permissions.
 * 
 * This is the foundation module with no dependencies on other business modules.
 * 
 * Responsibilities:
 * - User authentication with JWT tokens
 * - Role-based access control
 * - Permission validation
 * - Token lifecycle management (issue, refresh, revoke)
 * 
 * Key Components:
 * - AuthenticationService: Handles login, token generation, refresh, logout
 * - JwtTokenProvider: Creates and validates JWT tokens
 * - UserRepository: User entity persistence
 * - RoleRepository: Role and permission persistence
 * - RefreshTokenRepository: Refresh token storage with hashing
 */
@org.springframework.modulith.ApplicationModule(
    displayName = "Identity Module",
    allowedDependencies = {}
)
package com.erp.identity;
