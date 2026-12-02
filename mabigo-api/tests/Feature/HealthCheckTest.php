<?php

it('returns ok with an ISO 8601 time', function () {
    $response = $this->getJson('/api/v1/health');

    $response->assertOk()
        ->assertJsonStructure(['status', 'time'])
        ->assertJsonPath('status', 'ok');

    $time = $response->json('time');
    expect(DateTimeImmutable::createFromFormat(DATE_ATOM, $time))->not->toBeFalse();
});

it('serves the health check without an Accept header', function () {
    $this->get('/api/v1/health')->assertOk()->assertJsonPath('status', 'ok');
});

it('sends the length of API answers so a cut connection is noticed', function () {
    foreach (['/api/v1/config', '/api/v1/guest/me'] as $url) {
        $res = $this->getJson($url);
        expect((int) $res->headers->get('Content-Length'))->toBe(strlen($res->getContent()));
    }
});
