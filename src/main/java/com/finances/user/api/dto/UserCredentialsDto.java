package com.finances.user.api.dto;

public record UserCredentialsDto(Long id, String email, String passwordHash) {}
