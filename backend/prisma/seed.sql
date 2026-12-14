-- Aman dijalankan berulang kali.
INSERT INTO categories (id, name) VALUES
  (1, 'Air & Gas'),
  (2, 'Listrik'),
  (3, 'Mandi'),
  (4, 'Dapur'),
  (5, 'Kebersihan'),
  (6, 'Lainnya')
ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name;
