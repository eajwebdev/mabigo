import { defineConfig } from 'vite';
import laravel from 'laravel-vite-plugin';
import tailwindcss from '@tailwindcss/vite';

// Windows: a terminal opened as "d:\..." (lowercase, e.g. VS Code) makes Tailwind treat the fonts in
// node_modules ("D:\...") as another drive and write broken URLs into the CSS. Use one spelling.
process.chdir(process.cwd().replace(/^[a-z]:/, (drive) => drive.toUpperCase()));

export default defineConfig({
    plugins: [
        laravel({
            input: ['resources/css/app.css', 'resources/js/app.js', 'resources/js/share.js'],
            refresh: true,
        }),
        tailwindcss(),
    ],
});
