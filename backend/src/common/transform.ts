import { Transform } from 'class-transformer';

/** API.md: teks dipangkas spasinya sebelum divalidasi. */
export const Trim = () =>
  Transform(({ value }) => (typeof value === 'string' ? value.trim() : value));
