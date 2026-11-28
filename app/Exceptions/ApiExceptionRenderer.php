<?php

namespace App\Exceptions;

use Illuminate\Auth\AuthenticationException;
use Illuminate\Database\Eloquent\ModelNotFoundException;
use Illuminate\Http\Exceptions\HttpResponseException;
use Illuminate\Http\JsonResponse;
use Illuminate\Validation\ValidationException;
use stdClass;
use Symfony\Component\HttpFoundation\Response;
use Symfony\Component\HttpKernel\Exception\HttpExceptionInterface;
use Throwable;

/**
 * Turns every exception on /api/* into the MabiGo JSON error format:
 * { "message": "...", "errors": { field: [..] }, "code": "SNAKE_CASE_CODE" }
 */
class ApiExceptionRenderer
{
    /** @var array<int, string> */
    private const STATUS_CODES = [
        400 => 'BAD_REQUEST',
        401 => 'UNAUTHENTICATED',
        403 => 'FORBIDDEN',
        404 => 'NOT_FOUND',
        405 => 'METHOD_NOT_ALLOWED',
        409 => 'CONFLICT',
        413 => 'PAYLOAD_TOO_LARGE',
        415 => 'UNSUPPORTED_MEDIA_TYPE',
        419 => 'PAGE_EXPIRED',
        422 => 'UNPROCESSABLE',
        429 => 'TOO_MANY_REQUESTS',
        500 => 'SERVER_ERROR',
        503 => 'SERVICE_UNAVAILABLE',
    ];

    public function render(Throwable $e): Response
    {
        if ($e instanceof HttpResponseException) {
            return $e->getResponse();
        }

        if ($e instanceof ApiException) {
            return $this->json($e->getMessage(), $e->errorCode, $e->getStatusCode(), $e->errors, $e->getHeaders());
        }

        if ($e instanceof ValidationException) {
            return $this->json($e->getMessage(), 'VALIDATION_FAILED', $e->status, $e->errors());
        }

        if ($e instanceof AuthenticationException) {
            return $this->json('Unauthenticated.', 'UNAUTHENTICATED', 401);
        }

        if ($e instanceof HttpExceptionInterface) {
            $status = $e->getStatusCode();
            $message = $e->getPrevious() instanceof ModelNotFoundException
                ? 'Resource not found.'
                : ($e->getMessage() ?: (Response::$statusTexts[$status] ?? 'Error').'.');

            return $this->json($message, $this->codeForStatus($status), $status, [], $e->getHeaders());
        }

        $message = config('app.debug') ? $e->getMessage() : 'Server error.';

        return $this->json($message ?: 'Server error.', 'SERVER_ERROR', 500);
    }

    private function codeForStatus(int $status): string
    {
        return self::STATUS_CODES[$status] ?? 'HTTP_'.$status;
    }

    /**
     * @param  array<string, mixed>  $errors
     * @param  array<string, string>  $headers
     */
    private function json(string $message, string $code, int $status, array $errors = [], array $headers = []): JsonResponse
    {
        return new JsonResponse([
            'message' => $message,
            'errors' => $errors === [] ? new stdClass : $errors,
            'code' => $code,
        ], $status, $headers);
    }
}
