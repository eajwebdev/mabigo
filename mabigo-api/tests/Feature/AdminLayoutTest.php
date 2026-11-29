<?php

use App\Models\User;

beforeEach(function () {
    $this->withoutVite();
});

it('shows the MabiGo logo in the admin layout', function () {
    $this->actingAs(User::factory()->admin()->create())
        ->get('/admin')
        ->assertOk()
        ->assertSee('images/mabigo/mabigo-logo-horizontal-notag.svg', false)
        ->assertSee('alt="MabiGo"', false)
        ->assertSee('favicon.svg', false);
});

it('shows the EAJ credit footer linking to the Facebook page in a new tab', function () {
    $html = $this->actingAs(User::factory()->admin()->create())->get('/admin')->assertOk()->getContent();

    expect($html)
        ->toContain('href="https://www.facebook.com/eajwebdev"')
        ->toContain('target="_blank"')
        ->toContain('rel="noopener"')
        ->toContain('images/eaj/eaj-mark-on-light.png')
        ->toContain('Powered by <span class="font-semibold">EAJ Web Development Services</span>');
});

it('shows the EAJ credit under the login card', function () {
    $this->get('/admin/login')
        ->assertOk()
        ->assertSee('href="https://www.facebook.com/eajwebdev"', false)
        ->assertSee('images/eaj/eaj-mark-on-dark.png', false);
});

it('takes the EAJ link from config', function () {
    expect(config('mabigo.eaj_facebook_url'))->toBe('https://www.facebook.com/eajwebdev');
});

it('shows the public landing page at the site root', function () {
    $this->get('/')->assertOk()->assertSee('Mabinayanon!')->assertSee(route('admin.login'), false);
});

it('serves the privacy policy and terms with the EAJ credit', function () {
    foreach (['/privacy' => 'RA 10173', '/terms' => 'LGU-approved'] as $url => $text) {
        $this->get($url)->assertOk()->assertSee($text)->assertSee('href="https://www.facebook.com/eajwebdev"', false);
    }
});
