export type BookRecord = {
  id: string;
  title: string;
  fileName: string;
  format: "epub" | "pdf";
  data: ArrayBuffer;
  addedAt: number;
  lastOpenedAt: number;
  folderId?: string | null;
  progress?: string;
  progressLabel?: string;
};

export type ReaderItemType = "highlight" | "note" | "bookmark";
export type HighlightRect = { x: number; y: number; width: number; height: number };
export type ReaderItem = {
  id: string;
  bookId: string;
  type: ReaderItemType;
  text: string;
  note?: string;
  color?: string;
  cfi?: string;
  page?: number;
  rects?: HighlightRect[];
  createdAt: number;
};

export type ReaderPrefs = {
  id: string;
  fontFamily: string;
  fontSize: number;
  lineHeight: number;
  textColor: string;
  pageColor: string;
  brightness: number;
  flow: "paginated" | "scrolled";
  direction: "auto" | "ltr" | "rtl";
};

export type BackupData = {
  version: 1;
  exportedAt: string;
  books: Array<Omit<BookRecord, "data"> & { data: string }>;
  items: ReaderItem[];
  prefs: ReaderPrefs[];
};

const DB_NAME = "goodreader-web";
const DB_VERSION = 2;
const BOOKS = "books";
const ITEMS = "readerItems";
const PREFS = "readerPrefs";

function openDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const request = indexedDB.open(DB_NAME, DB_VERSION);
    request.onupgradeneeded = () => {
      const db = request.result;
      if (!db.objectStoreNames.contains(BOOKS)) db.createObjectStore(BOOKS, { keyPath: "id" });
      if (!db.objectStoreNames.contains(ITEMS)) {
        const store = db.createObjectStore(ITEMS, { keyPath: "id" });
        store.createIndex("bookId", "bookId", { unique: false });
      }
      if (!db.objectStoreNames.contains(PREFS)) db.createObjectStore(PREFS, { keyPath: "id" });
    };
    request.onsuccess = () => {
      const db = request.result;
      db.onversionchange = () => db.close();
      resolve(db);
    };
    request.onerror = () => reject(request.error ?? new Error("Could not open local storage."));
  });
}

function requestValue<T>(request: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error ?? new Error("Local storage request failed."));
  });
}

export async function getBooks(): Promise<BookRecord[]> {
  const db = await openDb();
  try {
    const records = await requestValue(db.transaction(BOOKS, "readonly").objectStore(BOOKS).getAll()) as BookRecord[];
    return records.sort((a, b) => b.lastOpenedAt - a.lastOpenedAt);
  } finally { db.close(); }
}

export async function saveBook(book: BookRecord): Promise<void> {
  const db = await openDb();
  try { await requestValue(db.transaction(BOOKS, "readwrite").objectStore(BOOKS).put(book)); }
  finally { db.close(); }
}

export async function removeBook(id: string): Promise<void> {
  const db = await openDb();
  try {
    const tx = db.transaction([BOOKS, ITEMS, PREFS], "readwrite");
    tx.objectStore(BOOKS).delete(id);
    const itemStore = tx.objectStore(ITEMS);
    const index = itemStore.index("bookId");
    const cursorReq = index.openKeyCursor(IDBKeyRange.only(id));
    cursorReq.onsuccess = () => {
      const cursor = cursorReq.result;
      if (cursor) { itemStore.delete(cursor.primaryKey); cursor.continue(); }
    };
    tx.objectStore(PREFS).delete(id);
    await new Promise<void>((resolve, reject) => { tx.oncomplete = () => resolve(); tx.onerror = () => reject(tx.error); tx.onabort = () => reject(tx.error); });
  } finally { db.close(); }
}

export async function getItems(bookId: string): Promise<ReaderItem[]> {
  const db = await openDb();
  try {
    const store = db.transaction(ITEMS, "readonly").objectStore(ITEMS);
    const records = await requestValue(store.index("bookId").getAll(IDBKeyRange.only(bookId))) as ReaderItem[];
    return records.sort((a, b) => a.createdAt - b.createdAt);
  } finally { db.close(); }
}

export async function saveItem(item: ReaderItem): Promise<void> {
  const db = await openDb();
  try { await requestValue(db.transaction(ITEMS, "readwrite").objectStore(ITEMS).put(item)); }
  finally { db.close(); }
}

export async function deleteItem(id: string): Promise<void> {
  const db = await openDb();
  try { await requestValue(db.transaction(ITEMS, "readwrite").objectStore(ITEMS).delete(id)); }
  finally { db.close(); }
}

export async function getPrefs(bookId: string): Promise<ReaderPrefs | undefined> {
  const db = await openDb();
  try { return await requestValue(db.transaction(PREFS, "readonly").objectStore(PREFS).get(bookId)) as ReaderPrefs | undefined; }
  finally { db.close(); }
}

export async function savePrefs(prefs: ReaderPrefs): Promise<void> {
  const db = await openDb();
  try { await requestValue(db.transaction(PREFS, "readwrite").objectStore(PREFS).put(prefs)); }
  finally { db.close(); }
}

function toBase64(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = "";
  const chunkSize = 0x8000;
  for (let i = 0; i < bytes.length; i += chunkSize) binary += String.fromCharCode(...bytes.subarray(i, i + chunkSize));
  return btoa(binary);
}
function fromBase64(value: string): ArrayBuffer {
  const binary = atob(value);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes.buffer;
}

export async function exportBackup(): Promise<BackupData> {
  const db = await openDb();
  try {
    const tx = db.transaction([BOOKS, ITEMS, PREFS], "readonly");
    const [books, items, prefs] = await Promise.all([
      requestValue(tx.objectStore(BOOKS).getAll()) as Promise<BookRecord[]>,
      requestValue(tx.objectStore(ITEMS).getAll()) as Promise<ReaderItem[]>,
      requestValue(tx.objectStore(PREFS).getAll()) as Promise<ReaderPrefs[]>
    ]);
    return { version: 1, exportedAt: new Date().toISOString(), books: books.map(({ data, ...rest }) => ({ ...rest, data: toBase64(data) })), items, prefs };
  } finally { db.close(); }
}

export async function importBackup(data: BackupData): Promise<void> {
  if (data.version !== 1 || !Array.isArray(data.books) || !Array.isArray(data.items) || !Array.isArray(data.prefs)) {
    throw new Error("This is not a valid GoodReader backup.");
  }
  const db = await openDb();
  try {
    const tx = db.transaction([BOOKS, ITEMS, PREFS], "readwrite");
    const booksStore = tx.objectStore(BOOKS);
    for (const book of data.books) booksStore.put({ ...book, data: fromBase64(book.data) });
    const itemsStore = tx.objectStore(ITEMS);
    for (const item of data.items) itemsStore.put(item);
    const prefsStore = tx.objectStore(PREFS);
    for (const pref of data.prefs) prefsStore.put(pref);
    await new Promise<void>((resolve, reject) => { tx.oncomplete = () => resolve(); tx.onerror = () => reject(tx.error); tx.onabort = () => reject(tx.error); });
  } finally { db.close(); }
}
