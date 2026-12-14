package com.gloriane.boatiotbackend.dto;

import com.gloriane.boatiotbackend.entity.Role;

public record LoginResponse(String token, String username, Role role) { }
