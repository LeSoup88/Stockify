// Membuat src/metadata.ts: keterangan DTO dan endpoint untuk Swagger.
// Plugin Swagger hanya jalan saat `nest build`, padahal Vercel dan Vitest mengompilasi sendiri; file ini membuat hasilnya sama di mana pun.
// Jalankan `npm run docs:metadata` setiap DTO atau JSDoc endpoint berubah (juga dijalankan `npm run build`); file hasilnya di-commit karena Vercel tidak menjalankan skrip ini.
// Tes `docs.spec.ts` gagal bila file itu tertinggal.
// Argumen pertama (opsional): folder tujuan, bawaannya src/.
import { PluginMetadataGenerator } from '@nestjs/cli/lib/compiler/plugins/plugin-metadata-generator.js';
import { ReadonlyVisitor } from '@nestjs/swagger/plugin';

new PluginMetadataGenerator().generate({
  visitors: [new ReadonlyVisitor({ introspectComments: true, dtoFileNameSuffix: ['dto.ts'], controllerFileNameSuffix: ['controller.ts'], pathToSource: new URL('../src', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1'), debug: false })],
  outputDir: process.argv[2] ?? new URL('../src', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1'),
  tsconfigPath: 'tsconfig.build.json',
  printDiagnostics: false,
});
