<?php

use App\Livewire\Admin\Auth\Login;
use App\Models\Driver;
use App\Models\Ride;
use App\Models\User;
use Database\Seeders\BarangaySeeder;
use Illuminate\Support\Facades\RateLimiter;
use Livewire\Livewire;

beforeEach(fn () => $this->withoutVite());

it('signs in an active admin', function () {
    $admin = User::factory()->admin()->create(['email' => 'staff@mabinay.gov.ph']);

    Livewire::test(Login::class)
        ->set('email', 'staff@mabinay.gov.ph')
        ->set('password', 'password')
        ->call('login')
        ->assertRedirect(route('admin.dashboard'));

    $this->assertAuthenticatedAs($admin);
});

it('refuses wrong passwords, inactive admins and drivers', function () {
    User::factory()->admin()->create(['email' => 'staff@mabinay.gov.ph']);
    User::factory()->admin()->create(['email' => 'old@mabinay.gov.ph', 'is_active' => false]);
    $driver = Driver::factory()->approved()->create();
    $driver->user->update(['email' => 'driver@example.com', 'password' => 'password']);

    foreach ([['staff@mabinay.gov.ph', 'wrong'], ['old@mabinay.gov.ph', 'password'], ['driver@example.com', 'password']] as [$email, $password]) {
        Livewire::test(Login::class)->set('email', $email)->set('password', $password)->call('login')->assertHasErrors('email');
    }

    $this->assertGuest();
});

it('throttles login after 5 failures', function () {
    User::factory()->admin()->create(['email' => 'staff@mabinay.gov.ph']);

    foreach (range(1, 5) as $i) {
        Livewire::test(Login::class)->set('email', 'staff@mabinay.gov.ph')->set('password', 'nope')->call('login');
    }

    Livewire::test(Login::class)->set('email', 'staff@mabinay.gov.ph')->set('password', 'password')->call('login')
        ->assertHasErrors('email');
    expect(RateLimiter::tooManyAttempts('admin-login:staff@mabinay.gov.ph|127.0.0.1', 5))->toBeTrue();
    $this->assertGuest();
});

it('sends guests to the login page', function () {
    $this->get('/admin/drivers')->assertRedirect('/admin/login');
});

it('keeps a signed-in driver out of the admin panel', function () {
    $driver = Driver::factory()->approved()->create();

    $this->actingAs($driver->user)->get('/admin')->assertRedirect('/admin/login');
});

it('limits the Admins page to super admins', function () {
    $this->actingAs(User::factory()->admin()->create())->get('/admin/admins')->assertForbidden();
    $this->actingAs(User::factory()->superAdmin()->create())->get('/admin/admins')->assertOk();
});

it('renders every admin page with the EAJ credit opening Facebook in a new tab', function () {
    $this->seed(BarangaySeeder::class);
    $driver = Driver::factory()->pending()->create();
    $ride = Ride::factory()->completed()->create();
    $admin = User::factory()->superAdmin()->create();

    $pages = [
        '/admin', '/admin/approvals', "/admin/approvals/{$driver->id}", '/admin/drivers', "/admin/drivers/{$driver->id}",
        '/admin/live-map', '/admin/history', '/admin/rides', "/admin/rides/{$ride->id}", '/admin/sos', '/admin/reports',
        '/admin/fares', '/admin/settings', '/admin/admins', '/admin/about',
    ];

    foreach ($pages as $page) {
        $html = $this->actingAs($admin)->get($page)->assertOk()->getContent();

        expect($html)->toMatch('#<a\s+href="https://www\.facebook\.com/eajwebdev"\s+target="_blank"\s+rel="noopener"#', "EAJ footer missing on {$page}");
    }
});

it('shows the full EAJ logo and Facebook button on About', function () {
    $this->actingAs(User::factory()->admin()->create())->get('/admin/about')
        ->assertOk()
        ->assertSee('images/eaj/eaj-logo-full-on-light.png', false)
        ->assertSee('A project of the LGU of Mabinay, an initiative of the Municipal Mayor')
        ->assertSee('Developed by EAJ Web Development Services')
        ->assertDontSee('donated')
        ->assertSee('mailto:abriljredwin@gmail.com', false)
        ->assertSee('Edwin Abril Jr., Lead Developer')
        ->assertSee('Visit EAJ on Facebook');
});
