package com.encore.auth;

public record LoginResult(TokenResponse tokens, String refreshToken) {

}
