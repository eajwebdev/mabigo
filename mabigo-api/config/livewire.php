<?php

/*
| Only what MabiGo changes; every other Livewire option keeps the package default.
| APKs are 10-20 MB and rural uploads are slow, so admins get a bigger and longer upload window
| (Admin > App Updates). The PHP limits must allow it too: upload_max_filesize / post_max_size
| (public/.user.ini on shared hosting, php.ini on a VPS).
*/
return [
    'temporary_file_upload' => [
        'disk' => null,
        'rules' => ['required', 'file', 'max:153600'], // 150 MB
        'directory' => null,
        'middleware' => 'throttle:20,1',
        'preview_mimes' => ['png', 'gif', 'bmp', 'svg', 'jpg', 'jpeg', 'webp'],
        'max_upload_time' => 20, // minutes
        'cleanup' => true,
    ],
];
