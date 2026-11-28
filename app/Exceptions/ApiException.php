<?php

namespace App\Exceptions;

use Symfony\Component\HttpKernel\Exception\HttpException;

/**
 * Business-rule error for the API, rendered as
 * { "message": "...", "errors": {...}, "code": "SNAKE_CASE_CODE" }.
 *
 * Example: throw new ApiException('Driver is not approved yet.', 'DRIVER_NOT_APPROVED', 403);
 */
class ApiException extends HttpException
{
    /**
     * @param  array<string, list<string>>  $errors
     */
    public function __construct(
        string $message,
        public readonly string $errorCode,
        int $status = 400,
        public readonly array $errors = [],
        array $headers = [],
    ) {
        parent::__construct($status, $message, null, $headers);
    }
}
