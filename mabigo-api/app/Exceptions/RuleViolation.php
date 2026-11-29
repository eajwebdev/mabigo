<?php

namespace App\Exceptions;

/**
 * A business rule was broken (e.g. "Approve is blocked: license expired").
 * Rendered as JSON on the API; shown as an error message in the admin panel.
 */
class RuleViolation extends ApiException
{
    public function __construct(string $message, string $errorCode = 'RULE_VIOLATION', int $status = 422, array $errors = [])
    {
        parent::__construct($message, $errorCode, $status, $errors);
    }
}
