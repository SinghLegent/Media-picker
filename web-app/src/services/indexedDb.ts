import { openDB, DBSchema } from 'idb';
import { HistoryRecord, UserSettings, VaultFileRecord } from '../types/media';

interface MediaVaultDB extends DBSchema {
  files: {
    key: string;
    value: VaultFileRecord;
    indexes: { 'by-created': number };
  };
  history: {
    key: string;
    value: HistoryRecord;
    indexes: { 'by-created': number };
  };
  settings: {
    key: string;
    value: UserSettings;
  };
}

export const DEFAULT_SETTINGS: UserSettings = {
  defaultVideoQuality: 'highest',
  defaultAudioFormat: 'mp3',
  defaultAudioBitrate: 256,
  defaultDownloadLocation: 'Browser Downloads / iOS Files',
  theme: 'dark',
  localAdapterUrl: 'http://127.0.0.1:8787'
};

const dbPromise = openDB<MediaVaultDB>('media-vault-local-db', 1, {
  upgrade(db) {
    const fileStore = db.createObjectStore('files', { keyPath: 'id' });
    fileStore.createIndex('by-created', 'createdAt');
    const histStore = db.createObjectStore('history', { keyPath: 'id' });
    histStore.createIndex('by-created', 'createdAt');
    db.createObjectStore('settings');
  }
});

export async function getAllVaultFiles(): Promise<VaultFileRecord[]> {
  const db = await dbPromise;
  const items = await db.getAll('files');
  return items.sort((a, b) => b.createdAt - a.createdAt);
}

export async function saveVaultFile(record: VaultFileRecord): Promise<void> {
  const db = await dbPromise;
  await db.put('files', record);
}

export async function deleteVaultFile(id: string): Promise<void> {
  const db = await dbPromise;
  await db.delete('files', id);
}

export async function clearAllVaultFiles(): Promise<void> {
  const db = await dbPromise;
  await db.clear('files');
}

export async function getAllHistory(): Promise<HistoryRecord[]> {
  const db = await dbPromise;
  const items = await db.getAll('history');
  return items.sort((a, b) => b.createdAt - a.createdAt);
}

export async function addHistoryRecord(entry: HistoryRecord): Promise<void> {
  const db = await dbPromise;
  await db.put('history', entry);
}

export async function deleteHistoryRecord(id: string): Promise<void> {
  const db = await dbPromise;
  await db.delete('history', id);
}

export async function clearAllHistory(): Promise<void> {
  const db = await dbPromise;
  await db.clear('history');
}

export async function getSettings(): Promise<UserSettings> {
  const db = await dbPromise;
  const saved = await db.get('settings', 'user');
  return saved ? { ...DEFAULT_SETTINGS, ...saved } : DEFAULT_SETTINGS;
}

export async function saveSettings(settings: UserSettings): Promise<void> {
  const db = await dbPromise;
  await db.put('settings', settings, 'user');
}
