// Daftar tetap. `key` ikon = nama ikon Lucide (DESIGN bagian 6).

export const UNITS = [
  'butir', 'buah', 'botol', 'bungkus', 'tabung', 'galon', 'rol', 'kg', 'liter',
] as const;

export const ICONS = [
  'droplets', 'flame', 'zap', 'lightbulb', 'soap-dispenser-droplet', 'shower-head',
  'smile', 'scroll', 'toilet', 'egg', 'wheat', 'milk', 'coffee', 'cooking-pot',
  'utensils', 'spray-can', 'washing-machine', 'brush-cleaning', 'trash-2',
  'package', 'pill',
] as const;

export const AVATARS = [
  'cat', 'dog', 'bird', 'rabbit', 'squirrel', 'turtle', 'fish', 'panda',
] as const;

// ID kategori mengikuti prisma/seed.sql.
const AIR_GAS = 1;
const LISTRIK = 2;
const MANDI = 3;
const DAPUR = 4;
const KEBERSIHAN = 5;
const LAINNYA = 6;

export const CATEGORY_IDS = [AIR_GAS, LISTRIK, MANDI, DAPUR, KEBERSIHAN, LAINNYA];

type Suggestion = {
  name: string;
  categoryId: number;
  iconKey: (typeof ICONS)[number];
  unit: (typeof UNITS)[number];
};

const suggest = (
  name: string,
  categoryId: number,
  iconKey: Suggestion['iconKey'],
  unit: Suggestion['unit'],
): Suggestion => ({ name, categoryId, iconKey, unit });

export const SUGGESTIONS: Suggestion[] = [
  suggest('Galon', AIR_GAS, 'droplets', 'galon'),
  suggest('Gas LPG', AIR_GAS, 'flame', 'tabung'),
  suggest('Token Listrik', LISTRIK, 'zap', 'buah'),
  suggest('Lampu', LISTRIK, 'lightbulb', 'buah'),
  suggest('Sabun', MANDI, 'soap-dispenser-droplet', 'botol'),
  suggest('Sampo', MANDI, 'shower-head', 'botol'),
  suggest('Pasta Gigi', MANDI, 'smile', 'buah'),
  suggest('Tisu', MANDI, 'scroll', 'bungkus'),
  suggest('Pembersih Toilet', MANDI, 'toilet', 'botol'),
  suggest('Telur', DAPUR, 'egg', 'butir'),
  suggest('Beras', DAPUR, 'wheat', 'kg'),
  suggest('Susu', DAPUR, 'milk', 'liter'),
  suggest('Kopi', DAPUR, 'coffee', 'bungkus'),
  suggest('Teh', DAPUR, 'coffee', 'bungkus'),
  suggest('Gula', DAPUR, 'utensils', 'kg'),
  suggest('Garam', DAPUR, 'utensils', 'bungkus'),
  suggest('Minyak Goreng', DAPUR, 'cooking-pot', 'liter'),
  suggest('Mi Instan', DAPUR, 'cooking-pot', 'bungkus'),
  suggest('Deterjen', KEBERSIHAN, 'washing-machine', 'bungkus'),
  suggest('Sabun Cuci Piring', KEBERSIHAN, 'spray-can', 'botol'),
  suggest('Pembersih Lantai', KEBERSIHAN, 'brush-cleaning', 'botol'),
  suggest('Kantong Sampah', KEBERSIHAN, 'trash-2', 'rol'),
  suggest('Obat', LAINNYA, 'pill', 'buah'),
];

/** Isi awal household baru (PRD 5.3). Semua mulai Aman. */
export const TEMPLATE_ITEMS = [
  { name: 'Galon', categoryId: AIR_GAS, iconKey: 'droplets', quantity: 1, unit: 'galon', lowThreshold: 0 },
  { name: 'Gas LPG', categoryId: AIR_GAS, iconKey: 'flame', quantity: 1, unit: 'tabung', lowThreshold: 0 },
  { name: 'Token Listrik', categoryId: LISTRIK, iconKey: 'zap' },
  { name: 'Sabun', categoryId: MANDI, iconKey: 'soap-dispenser-droplet' },
  { name: 'Sampo', categoryId: MANDI, iconKey: 'shower-head' },
  { name: 'Pasta Gigi', categoryId: MANDI, iconKey: 'smile' },
  { name: 'Tisu', categoryId: MANDI, iconKey: 'scroll', quantity: 2, unit: 'bungkus', lowThreshold: 1 },
];
