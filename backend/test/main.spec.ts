import { Server } from 'node:http';

// Vercel mengganti listen() dengan fungsi yang tidak pernah memberi tahu "listening".
it('main.ts selesai dimuat walaupun listen() dicegat seperti di Vercel', async () => {
  const listen = vi
    .spyOn(Server.prototype, 'listen')
    .mockImplementation(function (this: Server) {
      return this;
    });
  await import('../src/main.js');
  await vi.waitFor(() => expect(listen).toHaveBeenCalled(), 5_000);
  listen.mockRestore();
  // Memuat seluruh server bisa lama saat berkas tes lain berjalan bersamaan.
}, 30_000);
