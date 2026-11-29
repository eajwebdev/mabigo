<?php

use App\Exceptions\ApiException;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Route;

beforeEach(function () {
    Route::middleware('api')->prefix('api/v1/_test')->group(function () {
        Route::post('/validate', fn (Request $request) => $request->validate([
            'name' => ['required', 'string'],
            'mobile' => ['required', 'digits:11'],
        ]));
        Route::get('/auth', fn () => 'secret')->middleware('auth:sanctum');
        Route::get('/business', fn () => throw new ApiException(
            'Driver is not approved yet.', 'DRIVER_NOT_APPROVED', 403
        ));
        Route::get('/crash', fn () => throw new RuntimeException('Boom with internals'));
    });
});

it('formats validation errors', function () {
    $this->postJson('/api/v1/_test/validate', ['mobile' => '123'])
        ->assertStatus(422)
        ->assertExactJsonStructure(['message', 'errors' => ['name', 'mobile'], 'code'])
        ->assertJsonPath('code', 'VALIDATION_FAILED');
});

it('formats unknown routes as NOT_FOUND even without an Accept header', function () {
    $this->get('/api/v1/does-not-exist')
        ->assertNotFound()
        ->assertHeader('Content-Type', 'application/json')
        ->assertExactJsonStructure(['message', 'errors', 'code'])
        ->assertJsonPath('code', 'NOT_FOUND');
});

it('formats unauthenticated requests', function () {
    $this->get('/api/v1/_test/auth')
        ->assertUnauthorized()
        ->assertJsonPath('code', 'UNAUTHENTICATED');
});

it('formats wrong HTTP methods', function () {
    $this->deleteJson('/api/v1/health')
        ->assertStatus(405)
        ->assertJsonPath('code', 'METHOD_NOT_ALLOWED');
});

it('formats business rule errors with their own code', function () {
    $this->getJson('/api/v1/_test/business')
        ->assertForbidden()
        ->assertExactJson([
            'message' => 'Driver is not approved yet.',
            'errors' => [],
            'code' => 'DRIVER_NOT_APPROVED',
        ]);
});

it('returns errors as a JSON object, never an array', function () {
    $body = $this->getJson('/api/v1/_test/business')->getContent();

    expect($body)->toContain('"errors":{}');
});

it('hides internal error messages when debug is off', function () {
    config(['app.debug' => false]);

    $this->getJson('/api/v1/_test/crash')
        ->assertStatus(500)
        ->assertJsonPath('code', 'SERVER_ERROR')
        ->assertJsonPath('message', 'Server error.');
});
