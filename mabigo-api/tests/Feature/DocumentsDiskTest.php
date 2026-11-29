<?php

use App\Models\User;
use App\Support\DocumentUrl;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;

it('stores documents outside the public folder', function () {
    $root = realpath(config('filesystems.disks.documents.root')) ?: config('filesystems.disks.documents.root');
    $public = realpath(public_path());

    expect(config('mabigo.documents_disk'))->toBe('documents')
        ->and(config('filesystems.disks.documents.visibility'))->toBe('private')
        ->and(config('filesystems.disks.documents.serve'))->toBeFalse()
        ->and(Str::startsWith(strtolower($root), strtolower($public)))->toBeFalse()
        ->and(Str::startsWith(strtolower($root), strtolower(realpath(storage_path()))))->toBeTrue();
});

it('has no public url for documents', function () {
    expect(config('filesystems.disks.documents'))->not->toHaveKey('url');
});

it('serves a document to a signed-in user with a valid signature', function () {
    Storage::fake('documents');
    Storage::disk('documents')->put('drivers/1/license-front.jpg', 'fake-image');

    $this->actingAs(User::factory()->create())
        ->get(DocumentUrl::temporary('drivers/1/license-front.jpg'))
        ->assertOk()
        ->assertHeader('X-Content-Type-Options', 'nosniff');
});

it('rejects a document request without a signature', function () {
    Storage::fake('documents');
    Storage::disk('documents')->put('drivers/1/license-front.jpg', 'fake-image');

    $this->actingAs(User::factory()->create())
        ->get('/admin/documents/drivers/1/license-front.jpg')
        ->assertForbidden();
});

it('rejects a signed document request from a guest', function () {
    Storage::fake('documents');
    Storage::disk('documents')->put('drivers/1/license-front.jpg', 'fake-image');

    $this->get(DocumentUrl::temporary('drivers/1/license-front.jpg'))
        ->assertRedirect('/admin/login');
});

it('rejects an expired document link', function () {
    Storage::fake('documents');
    Storage::disk('documents')->put('drivers/1/license-front.jpg', 'fake-image');
    $url = DocumentUrl::temporary('drivers/1/license-front.jpg', 1);

    $this->travel(2)->minutes();

    $this->actingAs(User::factory()->create())->get($url)->assertForbidden();
});

it('blocks path traversal', function () {
    Storage::fake('documents');

    $this->actingAs(User::factory()->create())
        ->get(DocumentUrl::temporary('../../.env'))
        ->assertNotFound();
});
