package br.com.leme.auth;

public record CsrfResponse(String headerName, String token) {
}
