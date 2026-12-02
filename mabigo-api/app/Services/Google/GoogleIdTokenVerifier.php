<?php

namespace App\Services\Google;

use App\Exceptions\ApiException;
use Firebase\JWT\JWK;
use Firebase\JWT\JWT;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\Http;
use Throwable;

/**
 * Verifies the ID token that the Android apps get from "Sign in with Google":
 * signature (Google's published keys), issuer, audience (our client id), expiry, verified e-mail.
 */
class GoogleIdTokenVerifier
{
    public const KEYS_URL = 'https://www.googleapis.com/oauth2/v3/certs';

    private const CACHE_KEY = 'google.jwks';

    private const ISSUERS = ['accounts.google.com', 'https://accounts.google.com'];

    public static function clientId(): ?string
    {
        return config('services.google.client_id') ?: null;
    }

    public function verify(string $idToken): GoogleIdentity
    {
        $clientId = self::clientId();
        if ($clientId === null) {
            throw new ApiException('Google sign-in is not available.', 'GOOGLE_NOT_CONFIGURED', 409);
        }

        $claims = $this->decode($idToken);

        if (! in_array($claims->iss ?? null, self::ISSUERS, true)
            || ($claims->aud ?? null) !== $clientId
            || blank($claims->sub ?? null) || blank($claims->email ?? null)
            || ! filter_var($claims->email_verified ?? false, FILTER_VALIDATE_BOOL)) {
            throw $this->invalid();
        }

        return new GoogleIdentity((string) $claims->sub, mb_strtolower((string) $claims->email), $claims->name ?? null);
    }

    private function decode(string $idToken): object
    {
        $header = json_decode((string) base64_decode(strtr(explode('.', $idToken)[0], '-_', '+/')), true);
        $kid = is_array($header) ? ($header['kid'] ?? null) : null;
        if (! is_string($kid)) {
            throw $this->invalid();
        }

        try {
            $keys = $this->keys();
            if (! collect($keys['keys'] ?? [])->contains('kid', $kid)) {
                // Google rotated its keys. Refresh at most once a minute, whatever tokens are sent.
                if (Cache::add(self::CACHE_KEY.'.refresh', true, 60)) {
                    $keys = $this->keys(refresh: true);
                }
            }
            $previous = JWT::$leeway;
            JWT::$leeway = 60;
            try {
                return JWT::decode($idToken, JWK::parseKeySet($keys, 'RS256'));
            } finally {
                JWT::$leeway = $previous;
            }
        } catch (ApiException $e) {
            throw $e;
        } catch (Throwable) {
            throw $this->invalid();
        }
    }

    /** @return array{keys: list<array<string, string>>} */
    private function keys(bool $refresh = false): array
    {
        if ($refresh) {
            Cache::forget(self::CACHE_KEY);
        }

        return Cache::remember(self::CACHE_KEY, 3600, function () {
            try {
                return Http::timeout(8)->retry(2, 200)->get(self::KEYS_URL)->throw()->json();
            } catch (Throwable) {
                throw new ApiException('Google could not be reached. Please try again.', 'GOOGLE_UNAVAILABLE', 503);
            }
        });
    }

    private function invalid(): ApiException
    {
        return new ApiException('Google sign-in failed. Please try again.', 'GOOGLE_TOKEN_INVALID', 422, [
            'google_id_token' => ['Google sign-in failed. Please try again.'],
        ]);
    }
}
