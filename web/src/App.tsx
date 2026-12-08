import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import ePub from "epubjs";
import * as pdfjsLib from "pdfjs-dist";
import {
  deleteItem, exportBackup, getBooks, getItems, getPrefs, importBackup, removeBook,
  saveBook, saveItem, savePrefs, type BookRecord, type ReaderItem, type ReaderPrefs, type HighlightRect
} from "./db";

pdfjsLib.GlobalWorkerOptions.workerSrc = new URL("pdfjs-dist/build/pdf.worker.min.mjs", import.meta.url).toString();

type ReaderState = { book: BookRecord; page: number; pages: number; cfi?: string };
type SelectionState = { text: string; cfi?: string; page?: number; rects?: HighlightRect[] };
type TocEntry = { label: string; href?: string; page?: number; children?: TocEntry[] };
type SearchResult = { label: string; excerpt: string; href?: string; page?: number; cfi?: string };
type Panel = "toc" | "search" | "annotations" | "settings" | "bookmarks" | null;

const DEFAULT_PREFS: Omit<ReaderPrefs, "id"> = {
  fontFamily: "Georgia", fontSize: 18, lineHeight: 1.65, textColor: "#292820", pageColor: "#fffdf7",
  brightness: 100, flow: "paginated", direction: "auto"
};
const HIGHLIGHT_COLORS = ["#ffe27a", "#9ed9b4", "#a9c8ff", "#f6a9c4", "#cbb5f3"];
const FONT_OPTIONS = ["Georgia", "Arial", "Verdana", "Trebuchet MS", "Palatino Linotype", "Times New Roman", "system-ui"];

function flattenToc(entries: TocEntry[], level = 0): Array<TocEntry & { level: number }> {
  return entries.flatMap(entry => [{ ...entry, level }, ...flattenToc(entry.children ?? [], level + 1)]);
}

export default function App() {
  const [books, setBooks] = useState<BookRecord[]>([]);
  const [reader, setReader] = useState<ReaderState | null>(null);
  const [items, setItems] = useState<ReaderItem[]>([]);
  const [prefs, setPrefs] = useState<ReaderPrefs>({ id: "", ...DEFAULT_PREFS });
  const [panel, setPanel] = useState<Panel>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [searchQuery, setSearchQuery] = useState("");
  const [searchResults, setSearchResults] = useState<SearchResult[]>([]);
  const [toc, setToc] = useState<TocEntry[]>([]);
  const [selection, setSelection] = useState<SelectionState | null>(null);
  const [showSelectionTools, setShowSelectionTools] = useState(false);
  const [activeHighlightColor, setActiveHighlightColor] = useState(HIGHLIGHT_COLORS[0]);
  const [noteDraft, setNoteDraft] = useState("");
  const [showNoteEditor, setShowNoteEditor] = useState(false);
  const [libraryQuery, setLibraryQuery] = useState("");
  const [selectedBooks, setSelectedBooks] = useState<string[]>([]);
  const [selectMode, setSelectMode] = useState(false);
  const [folderName, setFolderName] = useState("");
  const [folders, setFolders] = useState<Array<{ id: string; name: string }>>([]);
  const [activeFolder, setActiveFolder] = useState<string | null>(null);
  const [showFolderEditor, setShowFolderEditor] = useState(false);
  const [darkHome, setDarkHome] = useState(false);
  const [showShareEditor, setShowShareEditor] = useState(false);
  const [shareBackground, setShareBackground] = useState("#34382f");
  const [shareForeground, setShareForeground] = useState("#fffaf0");
  const [shareFont, setShareFont] = useState("Georgia");
  const [shareFontSize, setShareFontSize] = useState(44);
  const [shareShowBookTitle, setShareShowBookTitle] = useState(true);
  const [shareMarker, setShareMarker] = useState(false);

  const epubHost = useRef<HTMLDivElement>(null);
  const pdfCanvas = useRef<HTMLCanvasElement>(null);
  const pdfTextLayer = useRef<HTMLDivElement>(null);
  const pdfPageRef = useRef<HTMLDivElement>(null);
  const renditionRef = useRef<any>(null);
  const epubBookRef = useRef<any>(null);
  const pdfDocRef = useRef<pdfjsLib.PDFDocumentProxy | null>(null);
  const currentCfiRef = useRef<string | undefined>(undefined);

  const refresh = useCallback(async () => {
    try { setBooks(await getBooks()); }
    catch { setNotice("This browser could not open local book storage. Check private-browsing and storage settings."); }
  }, []);

  useEffect(() => {
    void refresh();
    try {
      const stored = JSON.parse(localStorage.getItem("goodreader-folders") || "[]") as Array<{ id: string; name: string }>;
      setFolders(stored);
    } catch { setFolders([]); }
  }, [refresh]);

  const filteredBooks = useMemo(() => books.filter(book => {
    const matchesText = book.title.toLowerCase().includes(libraryQuery.toLowerCase());
    return matchesText && (activeFolder === null || (activeFolder === "__unfiled" ? !book.folderId : book.folderId === activeFolder));
  }), [books, libraryQuery, activeFolder]);
  const currentItems = useMemo(() => items.filter(item => item.bookId === reader?.book.id), [items, reader?.book.id]);
  const highlights = currentItems.filter(item => item.type === "highlight");
  const notes = currentItems.filter(item => item.type === "note");
  const bookmarks = currentItems.filter(item => item.type === "bookmark");

  const reloadItems = useCallback(async (bookId: string) => setItems(await getItems(bookId)), []);

  async function importFiles(fileList: FileList | null) {
    if (!fileList?.length) return;
    setBusy(true); setNotice("");
    try {
      for (const file of Array.from(fileList)) {
        const ext = file.name.split(".").pop()?.toLowerCase();
        if (ext !== "epub" && ext !== "pdf") { setNotice("Unsupported file skipped: " + file.name); continue; }
        if (file.size > 250 * 1024 * 1024) { setNotice("File is larger than 250 MB and was skipped: " + file.name); continue; }
        const data = await file.arrayBuffer();
        const now = Date.now();
        await saveBook({ id: crypto.randomUUID(), title: file.name.replace(/\.(epub|pdf)$/i, ""), fileName: file.name, format: ext, data, addedAt: now, lastOpenedAt: now, folderId: activeFolder === "__unfiled" ? null : activeFolder });
      }
      await refresh();
    } catch (error) { setNotice(error instanceof Error ? error.message : "Import failed."); }
    finally { setBusy(false); }
  }

  async function openBook(book: BookRecord) {
    setNotice(""); setSelection(null); setShowSelectionTools(false); setPanel(null);
    const updated = { ...book, lastOpenedAt: Date.now() };
    await saveBook(updated);
    await reloadItems(book.id);
    const storedPrefs = await getPrefs(book.id);
    setPrefs(storedPrefs ?? { id: book.id, ...DEFAULT_PREFS });
    const restoredPage = book.format === "pdf" ? Math.max(1, Number(book.progress) || 1) : 1;
    setReader({ book: updated, page: restoredPage, pages: 1, cfi: book.format === "epub" ? book.progress : undefined });
  }

  function closeReader() {
    try { renditionRef.current?.destroy(); epubBookRef.current?.destroy(); pdfDocRef.current?.destroy(); } catch { /* already closed */ }
    renditionRef.current = null; epubBookRef.current = null; pdfDocRef.current = null;
    setReader(null); setPanel(null); setSelection(null); setShowSelectionTools(false); setItems([]); setToc([]);
  }

  const saveCurrentProgress = useCallback(async (next: ReaderState, cfi?: string) => {
    const progress = next.book.format === "pdf" ? String(next.page) : (cfi ?? next.cfi ?? "");
    const updated = { ...next.book, progress, progressLabel: next.book.format === "pdf" ? `Page ${next.page}` : "Last position saved", lastOpenedAt: Date.now() };
    await saveBook(updated);
    setReader(current => current ? { ...current, book: updated, cfi: cfi ?? current.cfi } : current);
  }, []);

  const renderPdf = useCallback(async (book: BookRecord, pageNumber: number) => {
    if (!pdfCanvas.current || !pdfTextLayer.current || !pdfPageRef.current) return;
    const doc = pdfDocRef.current ?? await pdfjsLib.getDocument({ data: book.data.slice(0) }).promise;
    pdfDocRef.current = doc;
    const page = await doc.getPage(pageNumber);
    const base = page.getViewport({ scale: 1 });
    const availableWidth = Math.max(280, Math.min(window.innerWidth - 38, 1100));
    const scale = Math.min(1.9, availableWidth / base.width);
    const viewport = page.getViewport({ scale });
    const canvas = pdfCanvas.current;
    const ctx = canvas.getContext("2d");
    if (!ctx) return;
    canvas.width = Math.ceil(viewport.width); canvas.height = Math.ceil(viewport.height);
    canvas.style.width = `${viewport.width}px`; canvas.style.height = `${viewport.height}px`;
    pdfPageRef.current.style.width = `${viewport.width}px`; pdfPageRef.current.style.height = `${viewport.height}px`;
    await page.render({ canvasContext: ctx, viewport }).promise;

    const layer = pdfTextLayer.current;
    layer.replaceChildren(); layer.style.width = `${viewport.width}px`; layer.style.height = `${viewport.height}px`;
    const textContent = await page.getTextContent();
    for (const raw of textContent.items) {
      const item = raw as any;
      if (!item.str || !item.transform) continue;
      const tx = pdfjsLib.Util.transform(viewport.transform, item.transform);
      const fontSize = Math.max(3, Math.hypot(tx[2], tx[3]));
      const span = document.createElement("span");
      span.textContent = item.str;
      span.style.left = `${tx[4]}px`; span.style.top = `${tx[5] - fontSize}px`;
      span.style.fontSize = `${fontSize}px`; span.style.height = `${fontSize * 1.2}px`;
      span.style.width = `${Math.max(1, item.width * scale)}px`;
      span.style.fontFamily = item.fontName || "sans-serif";
      layer.appendChild(span);
    }
    const pageHighlights = items.filter(item => item.type === "highlight" && item.page === pageNumber && item.rects?.length);
    layer.querySelectorAll(".pdf-saved-highlight").forEach(node => node.remove());
    for (const item of pageHighlights) for (const rect of item.rects ?? []) {
      const mark = document.createElement("div"); mark.className = "pdf-saved-highlight";
      mark.style.left = `${rect.x * viewport.width}px`; mark.style.top = `${rect.y * viewport.height}px`;
      mark.style.width = `${rect.width * viewport.width}px`; mark.style.height = `${rect.height * viewport.height}px`;
      mark.style.background = item.color || HIGHLIGHT_COLORS[0]; mark.style.zIndex = "1"; layer.appendChild(mark);
    }
    setReader(current => current ? { ...current, page: pageNumber, pages: doc.numPages } : current);
  }, [items]);

  useEffect(() => {
    if (!reader || reader.book.format !== "pdf") return;
    let cancelled = false;
    void renderPdf(reader.book, reader.page).then(() => {
      if (!cancelled) void saveCurrentProgress({ ...reader, pages: pdfDocRef.current?.numPages ?? reader.pages });
    }).catch(() => setNotice("Could not render this PDF page. The file may be damaged or protected."));
    return () => { cancelled = true; };
  }, [reader?.book.id, reader?.page, reader?.book.data, renderPdf]);

  useEffect(() => {
    if (!reader || reader.book.format !== "epub" || !epubHost.current) return;
    const book = ePub(reader.book.data.slice(0));
    const rendition = book.renderTo(epubHost.current, { width: "100%", height: "100%", spread: "none", flow: prefs.flow, allowScriptedContent: false });
    epubBookRef.current = book; renditionRef.current = rendition;
    const applyTheme = () => {
      const language = String((book as any)?.package?.metadata?.language ?? (book as any)?.packaging?.metadata?.language ?? "");
      const autoDirection = /^(fa|ar|he|ur|ps|sd)([-_]|$)/i.test(language) ? "rtl" : "ltr";
      const direction = prefs.direction === "auto" ? autoDirection : prefs.direction;
      rendition.themes.default({
        "body": { "font-family": `${prefs.fontFamily}, serif !important`, "font-size": `${prefs.fontSize}px !important`, "line-height": `${prefs.lineHeight} !important`, "color": `${prefs.textColor} !important`, "background": `${prefs.pageColor} !important`, "padding": "1.1em !important", "direction": `${direction} !important`, "text-align": `${direction === "rtl" ? "right" : "left"} !important` },
        "p": { "line-height": `${prefs.lineHeight} !important`, "color": `${prefs.textColor} !important`, "direction": `${direction} !important`, "text-align": `${direction === "rtl" ? "right" : "left"} !important` },
        "a": { "color": "#8a6c38 !important" }
      });
    };
    const onSelected = (cfiRange: string, contents: any) => {
      const text = contents?.window?.getSelection?.()?.toString?.().trim() ?? "";
      if (text) { setSelection({ text, cfi: cfiRange }); setShowSelectionTools(true); }
    };
    const onRelocated = (location: any) => {
      const cfi = location?.start?.cfi;
      if (cfi) { currentCfiRef.current = cfi; void saveCurrentProgress({ ...reader, cfi }, cfi); }
    };
    rendition.on("selected", onSelected); rendition.on("relocated", onRelocated);
    applyTheme();
    void rendition.display(reader.book.progress || undefined).then(() => {
      applyTheme();
      for (const item of items.filter(entry => entry.type === "highlight" && entry.cfi)) {
        if (!item.cfi) continue;
        try { rendition.annotations.add("highlight", item.cfi, {}, () => undefined, item.id, { fill: item.color ?? HIGHLIGHT_COLORS[0], "fill-opacity": "0.38", "mix-blend-mode": "multiply" }); } catch { /* skip stale CFI */ }
      }
      const tocEntries = (book.navigation?.toc ?? []) as TocEntry[];
      setToc(tocEntries);
      currentCfiRef.current = reader.book.progress || undefined;
    }).catch(() => setNotice("Could not open this EPUB. The file may be incomplete."));
    return () => {
      try { rendition.destroy(); book.destroy(); } catch { /* teardown */ }
      if (renditionRef.current === rendition) renditionRef.current = null;
      if (epubBookRef.current === book) epubBookRef.current = null;
    };
  }, [reader?.book.id]); // rendition lifecycle is tied to the selected book

  useEffect(() => {
    if (!reader || reader.book.format !== "epub") return;
    try {
      renditionRef.current?.flow(prefs.flow);
      const language = String(epubBookRef.current?.package?.metadata?.language ?? epubBookRef.current?.packaging?.metadata?.language ?? "");
      const autoDirection = /^(fa|ar|he|ur|ps|sd)([-_]|$)/i.test(language) ? "rtl" : "ltr";
      const direction = prefs.direction === "auto" ? autoDirection : prefs.direction;
      renditionRef.current?.themes?.default({
        body: { "font-family": `${prefs.fontFamily}, serif !important`, "font-size": `${prefs.fontSize}px !important`, "line-height": `${prefs.lineHeight} !important`, color: `${prefs.textColor} !important`, background: `${prefs.pageColor} !important`, padding: "1.1em !important", direction: `${direction} !important`, "text-align": `${direction === "rtl" ? "right" : "left"} !important` },
        p: { "line-height": `${prefs.lineHeight} !important`, color: `${prefs.textColor} !important`, direction: `${direction} !important`, "text-align": `${direction === "rtl" ? "right" : "left"} !important` }
      });
    } catch { /* iframe may be between locations */ }
  }, [prefs, reader?.book.id]);

  useEffect(() => {
    if (!reader || reader.book.format !== "pdf") return;
    void (async () => {
      try {
        const pdfDocument = pdfDocRef.current;
        if (!pdfDocument) return;
        const outline = await pdfDocument.getOutline();
        const flattened: TocEntry[] = [];
        const walk = async (nodes: any[]) => {
          for (const node of nodes ?? []) {
            let page: number | undefined;
            try {
              const dest = typeof node.dest === "string" ? await pdfDocument.getDestination(node.dest) : node.dest;
              if (dest?.[0]) page = (await pdfDocument.getPageIndex(dest[0])) + 1;
            } catch { /* invalid outline target */ }
            flattened.push({ label: node.title || "Untitled", page });
            if (node.items?.length) await walk(node.items);
          }
        };
        await walk(outline ?? []); setToc(flattened);
      } catch { setToc([]); }
    })();
  }, [reader?.book.id, reader?.book.format]);

  async function turn(delta: number) {
    if (!reader) return;
    if (reader.book.format === "epub") {
      if (delta > 0) await renditionRef.current?.next(); else await renditionRef.current?.prev();
    } else {
      const next = Math.max(1, Math.min(reader.pages, reader.page + delta));
      if (next !== reader.page) setReader({ ...reader, page: next });
    }
  }

  async function changePrefs<K extends keyof ReaderPrefs>(key: K, value: ReaderPrefs[K]) {
    if (!reader) return;
    const next = { ...prefs, [key]: value };
    setPrefs(next); await savePrefs(next);
  }

  function selectedPdfRects(): HighlightRect[] {
    if (!pdfTextLayer.current) return [];
    const sel = window.getSelection();
    if (!sel || sel.rangeCount === 0) return [];
    const bounds = pdfTextLayer.current.getBoundingClientRect();
    return Array.from(sel.getRangeAt(0).getClientRects()).map(rect => ({
      x: Math.max(0, (rect.left - bounds.left) / bounds.width),
      y: Math.max(0, (rect.top - bounds.top) / bounds.height),
      width: Math.min(1, rect.width / bounds.width), height: Math.min(1, rect.height / bounds.height)
    })).filter(rect => rect.width > 0 && rect.height > 0);
  }

  function onPdfSelection() {
    if (!reader || reader.book.format !== "pdf") return;
    const text = window.getSelection()?.toString().trim() ?? "";
    if (!text) return;
    const rects = selectedPdfRects();
    setSelection({ text, page: reader.page, rects }); setShowSelectionTools(true);
  }

  async function addHighlight() {
    if (!reader || !selection) return;
    const item: ReaderItem = { id: crypto.randomUUID(), bookId: reader.book.id, type: "highlight", text: selection.text, color: activeHighlightColor, cfi: selection.cfi, page: selection.page, rects: selection.rects, createdAt: Date.now() };
    await saveItem(item); setItems(prev => [...prev, item]);
    if (item.cfi) {
      try { renditionRef.current?.annotations.add("highlight", item.cfi, {}, () => undefined, item.id, { fill: item.color, "fill-opacity": "0.38", "mix-blend-mode": "multiply" }); } catch { /* highlight remains saved */ }
    }
    setShowSelectionTools(false); setSelection(null); window.getSelection()?.removeAllRanges();
    setNotice("Highlight saved to this book.");
  }

  async function saveNote() {
    if (!reader || !selection) return;
    const item: ReaderItem = { id: crypto.randomUUID(), bookId: reader.book.id, type: "note", text: selection.text, note: noteDraft.trim(), cfi: selection.cfi, page: selection.page, rects: selection.rects, createdAt: Date.now() };
    if (!item.note) { setNotice("Write a note first."); return; }
    await saveItem(item); setItems(prev => [...prev, item]); setShowNoteEditor(false); setShowSelectionTools(false); setSelection(null); setNoteDraft("");
    window.getSelection()?.removeAllRanges(); setNotice("Note saved.");
  }

  async function addBookmark() {
    if (!reader) return;
    const item: ReaderItem = { id: crypto.randomUUID(), bookId: reader.book.id, type: "bookmark", text: reader.book.format === "pdf" ? `Page ${reader.page}` : "Saved reading position", cfi: reader.book.format === "epub" ? currentCfiRef.current : undefined, page: reader.book.format === "pdf" ? reader.page : undefined, createdAt: Date.now() };
    await saveItem(item); setItems(prev => [...prev, item]); setNotice("Bookmark saved.");
  }

  async function removeReaderItem(item: ReaderItem) {
    await deleteItem(item.id); setItems(prev => prev.filter(entry => entry.id !== item.id));
    if (item.cfi) { try { renditionRef.current?.annotations.remove(item.cfi, "highlight"); } catch { /* ignore */ } }
  }

  async function navigateToItem(item: ReaderItem) {
    if (!reader) return;
    setPanel(null);
    if (item.page && reader.book.format === "pdf") setReader({ ...reader, page: item.page });
    if (item.cfi && reader.book.format === "epub") await renditionRef.current?.display(item.cfi);
  }

  async function runSearch() {
    if (!reader || !searchQuery.trim()) return;
    setBusy(true); setSearchResults([]);
    const query = searchQuery.trim().toLocaleLowerCase();
    const results: SearchResult[] = [];
    try {
      if (reader.book.format === "pdf") {
        const doc = pdfDocRef.current ?? await pdfjsLib.getDocument({ data: reader.book.data.slice(0) }).promise;
        pdfDocRef.current = doc;
        for (let pageNumber = 1; pageNumber <= doc.numPages; pageNumber++) {
          const page = await doc.getPage(pageNumber);
          const content = await page.getTextContent();
          const text = content.items.map(item => (item as any).str ?? "").join(" ");
          const lower = text.toLocaleLowerCase(); let start = 0;
          while ((start = lower.indexOf(query, start)) !== -1) {
            results.push({ label: `Page ${pageNumber}`, excerpt: text.slice(Math.max(0, start - 65), Math.min(text.length, start + query.length + 95)).replace(/\s+/g, " "), page: pageNumber });
            start += query.length;
            if (results.length >= 100) break;
          }
          if (results.length >= 100) break;
        }
      } else {
        const book = epubBookRef.current;
        if (!book) throw new Error("EPUB is still opening. Try again in a moment.");
        for (const section of book.spine.items as any[]) {
          try {
            await section.load(book.load.bind(book));
            const matches = section.find(searchQuery) as any[];
            for (const match of matches ?? []) results.push({ label: section.href || "Book section", excerpt: match.excerpt || searchQuery, href: section.href, cfi: match.cfi });
            section.unload?.();
          } catch { /* skip malformed sections */ }
          if (results.length >= 100) break;
        }
      }
      setSearchResults(results); if (!results.length) setNotice("No matches found.");
    } catch (error) { setNotice(error instanceof Error ? error.message : "Search failed."); }
    finally { setBusy(false); }
  }

  async function openSearchResult(result: SearchResult) {
    if (!reader) return;
    if (result.page) setReader({ ...reader, page: result.page });
    else if (result.cfi) await renditionRef.current?.display(result.cfi);
    else if (result.href) await renditionRef.current?.display(result.href);
    setPanel(null);
  }

  async function navigateToc(entry: TocEntry) {
    if (!reader) return;
    if (entry.page) setReader({ ...reader, page: entry.page });
    else if (entry.href) await renditionRef.current?.display(entry.href);
    setPanel(null);
  }

  async function shareSelection() {
    if (!selection || !reader) return;
    const canvas = document.createElement("canvas"); canvas.width = 1080; canvas.height = 1350;
    const ctx = canvas.getContext("2d"); if (!ctx) return;
    ctx.fillStyle = "#eee8dc"; ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.fillStyle = shareBackground; ctx.fillRect(64, 64, canvas.width - 128, canvas.height - 128);
    ctx.fillStyle = "#d8cdbb"; ctx.font = "500 28px Georgia"; ctx.fillText("GOODREADER", 118, 160);
    const fontFace = shareFont === "system-ui" ? "Arial" : shareFont;
    ctx.font = `${shareFontSize}px "${fontFace}"`;
    const words = selection.text.split(/\s+/); const lines: string[] = []; let line = "";
    for (const word of words) {
      const test = line ? `${line} ${word}` : word;
      if (ctx.measureText(test).width > 820 && line) { lines.push(line); line = word; } else line = test;
    }
    if (line) lines.push(line);
    const lineHeight = shareFontSize * 1.48;
    const blockHeight = lines.length * lineHeight;
    let y = Math.max(290, Math.min(850, 610 - blockHeight / 2));
    ctx.textBaseline = "top";
    lines.forEach(text => {
      const metrics = ctx.measureText(text);
      const x = 118;
      if (shareMarker) {
        ctx.fillStyle = "rgba(255, 226, 122, 0.72)";
        ctx.fillRect(x - 8, y + shareFontSize * 0.2, Math.min(836, metrics.width + 16), shareFontSize * 1.05);
      }
      ctx.fillStyle = shareForeground; ctx.fillText(text, x, y); y += lineHeight;
    });
    ctx.fillStyle = "#c9bda9"; ctx.font = "26px Arial";
    if (shareShowBookTitle) ctx.fillText(reader.book.title.slice(0, 54), 118, 1160);
    ctx.fillText("A passage worth keeping", 118, 1210);
    const blob = await new Promise<Blob | null>(resolve => canvas.toBlob(resolve, "image/png"));
    if (!blob) { setNotice("Could not create the share image."); return; }
    const file = new File([blob], "goodreader-share.png", { type: "image/png" });
    try {
      if (navigator.share && (!navigator.canShare || navigator.canShare({ files: [file] }))) await navigator.share({ files: [file], title: reader.book.title, text: "Shared from GoodReader" });
      else {
        const url = URL.createObjectURL(blob); const a = document.createElement("a"); a.href = url; a.download = "goodreader-share.png"; a.click(); URL.revokeObjectURL(url);
        setNotice("Share image saved. Open it in Instagram to publish.");
      }
      setShowShareEditor(false);
    } catch (error) { if (!(error instanceof DOMException && error.name === "AbortError")) setNotice("Could not open the share sheet. You can try downloading the image instead."); }
  }

  async function changeFolder(bookId: string, folderId: string | null) {
    const book = books.find(entry => entry.id === bookId); if (!book) return;
    await saveBook({ ...book, folderId }); await refresh();
  }

  function persistFolders(next: Array<{ id: string; name: string }>) { setFolders(next); localStorage.setItem("goodreader-folders", JSON.stringify(next)); }
  function createFolder() {
    const name = folderName.trim(); if (!name) return;
    const folder = { id: crypto.randomUUID(), name };
    persistFolders([...folders, folder]); setFolderName(""); setShowFolderEditor(false); setActiveFolder(folder.id);
  }

  async function deleteSelectedBooks() {
    if (!selectedBooks.length) return;
    if (!window.confirm(`Remove ${selectedBooks.length} selected book(s) and their notes/highlights from this device?`)) return;
    for (const id of selectedBooks) await removeBook(id);
    setSelectedBooks([]); setSelectMode(false); await refresh();
  }

  async function exportLibraryBackup() {
    setBusy(true);
    try {
      const backup = await exportBackup();
      const blob = new Blob([JSON.stringify(backup)], { type: "application/json" });
      const url = URL.createObjectURL(blob); const a = document.createElement("a"); a.href = url; a.download = `goodreader-backup-${new Date().toISOString().slice(0, 10)}.json`; a.click(); URL.revokeObjectURL(url);
      setNotice("Backup exported. Keep this file somewhere safe.");
    } catch { setNotice("Could not export the library backup."); }
    finally { setBusy(false); }
  }

  async function importLibraryBackup(file: File | undefined) {
    if (!file) return;
    setBusy(true);
    try {
      const data = JSON.parse(await file.text()); await importBackup(data); await refresh(); setNotice("Backup restored to this device.");
    } catch (error) { setNotice(error instanceof Error ? error.message : "Could not restore this backup."); }
    finally { setBusy(false); }
  }

  function toggleSelectedBook(id: string) { setSelectedBooks(prev => prev.includes(id) ? prev.filter(value => value !== id) : [...prev, id]); }

  const panelTitle = panel === "toc" ? "Contents" : panel === "search" ? "Find in book" : panel === "annotations" ? "Highlights & notes" : panel === "bookmarks" ? "Bookmarks" : "Reading settings";

  return (
    <main className={darkHome ? "app dark" : "app"}>
      <header className="topbar">
        <button className="brand" onClick={closeReader} aria-label="GoodReader home"><span className="brand-mark">G</span><span>GoodReader</span></button>
        <div className="top-actions">
          <button className="icon-button" onClick={() => setDarkHome(value => !value)} aria-label="Toggle theme">{darkHome ? "☼" : "☾"}</button>
          <label className="import-button"><span>{busy ? "Working…" : "+ Add books"}</span><input type="file" accept=".epub,.pdf,application/epub+zip,application/pdf" multiple disabled={busy} onChange={event => { void importFiles(event.target.files); event.currentTarget.value = ""; }} /></label>
        </div>
      </header>

      {reader ? (
        <section className="reader">
          <div className="reader-toolbar">
            <button className="text-button" onClick={closeReader}>← Library</button>
            <div className="reader-title">{reader.book.title}</div>
            <div className="reader-format">{reader.book.format.toUpperCase()}</div>
            <div className="reader-tools">
              <button title="Contents" onClick={() => setPanel("toc")}>☷</button>
              <button title="Search" onClick={() => { setPanel("search"); setSearchResults([]); }}>⌕</button>
              <button title="Highlights and notes" onClick={() => setPanel("annotations")}>▤</button>
              <button title="Bookmarks" onClick={() => setPanel("bookmarks")}>♧</button>
              <button title="Reading settings" onClick={() => setPanel("settings")}>Aa</button>
              <button title="Save bookmark" onClick={() => void addBookmark()}>＋</button>
            </div>
          </div>

          <div className="reading-stage" style={{ background: prefs.pageColor }} onMouseUp={onPdfSelection}>
            {reader.book.format === "epub" ? <div className="epub-frame" ref={epubHost} style={{ background: prefs.pageColor, color: prefs.textColor }} /> : (
              <div className="pdf-page" ref={pdfPageRef}>
                <canvas className="pdf-canvas" ref={pdfCanvas} />
                <div className="pdf-text-layer" ref={pdfTextLayer} />
              </div>
            )}
            {prefs.brightness < 100 && <div className="brightness-overlay" style={{ opacity: (100 - prefs.brightness) / 100 }} />}
          </div>

          {showSelectionTools && selection && <div className="selection-tools">
            <span className="selection-preview">{selection.text.slice(0, 72)}{selection.text.length > 72 ? "…" : ""}</span>
            <div className="color-swatches">{HIGHLIGHT_COLORS.map(color => <button key={color} className={activeHighlightColor === color ? "swatch active" : "swatch"} style={{ background: color }} onClick={() => setActiveHighlightColor(color)} aria-label="Choose highlight colour" />)}</div>
            <button onClick={() => void addHighlight()}>Highlight</button>
            <button onClick={() => { setShowNoteEditor(true); setNoteDraft(""); }}>Note</button>
            <button onClick={() => setShowShareEditor(true)}>Share</button>
            <button className="quiet" onClick={() => { setShowSelectionTools(false); setSelection(null); }}>×</button>
          </div>}
          {showNoteEditor && <div className="note-popover"><strong>New note</strong><p>{selection?.text.slice(0, 130)}</p><textarea value={noteDraft} onChange={event => setNoteDraft(event.target.value)} placeholder="Write your note…" rows={3} /><div className="popover-actions"><button onClick={() => setShowNoteEditor(false)}>Cancel</button><button className="primary" onClick={() => void saveNote()}>Save note</button></div></div>}
          {showShareEditor && <div className="modal-backdrop"><div className="modal-card share-editor"><h2>Share passage</h2><p className="muted">Create a quote card for Instagram or save it as an image.</p><div className="share-preview" style={{ background: shareBackground, color: shareForeground }}><span>GOODREADER</span><p>{selection?.text.slice(0, 220)}</p><small>{shareShowBookTitle ? reader.book.title : "A passage worth keeping"}</small></div><label>Background colour<input type="color" value={shareBackground} onChange={event => setShareBackground(event.target.value)} /></label><label>Text colour<input type="color" value={shareForeground} onChange={event => setShareForeground(event.target.value)} /></label><label>Font<select value={shareFont} onChange={event => setShareFont(event.target.value)}>{FONT_OPTIONS.map(font => <option key={font} value={font}>{font}</option>)}</select></label><label>Text size <span>{shareFontSize}px</span><input type="range" min="28" max="58" value={shareFontSize} onChange={event => setShareFontSize(Number(event.target.value))} /></label><label className="share-check"><input type="checkbox" checked={shareShowBookTitle} onChange={event => setShareShowBookTitle(event.target.checked)} /> Include book title</label><label className="share-check"><input type="checkbox" checked={shareMarker} onChange={event => setShareMarker(event.target.checked)} /> Add marker highlight behind the quote</label><div className="popover-actions"><button onClick={() => setShowShareEditor(false)}>Cancel</button><button className="primary" onClick={() => void shareSelection()}>Create & share</button></div></div></div>}

          <div className="reader-controls">
            <button className="round-button" onClick={() => void turn(-1)} aria-label="Previous page">‹</button>
            <span>{reader.book.format === "pdf" ? `Page ${reader.page} of ${reader.pages}` : (prefs.flow === "scrolled" ? "Scroll mode" : "Page view")}</span>
            <button className="round-button" onClick={() => void turn(1)} aria-label="Next page">›</button>
          </div>

          {panel && <>
            <button className="panel-backdrop" onClick={() => setPanel(null)} aria-label="Close panel" />
            <aside className="reader-panel">
              <div className="panel-heading"><h2>{panelTitle}</h2><button onClick={() => setPanel(null)}>×</button></div>
              {panel === "toc" && <div className="panel-list">{toc.length ? flattenToc(toc).map((entry, index) => <button key={`${entry.label}-${index}`} className="toc-entry" style={{ paddingLeft: 16 + entry.level * 15 }} onClick={() => void navigateToc(entry)}>{entry.label}</button>) : <p className="muted">No table of contents is available for this book.</p>}</div>}
              {panel === "search" && <div className="panel-content"><div className="search-row"><input value={searchQuery} onChange={event => setSearchQuery(event.target.value)} onKeyDown={event => { if (event.key === "Enter") void runSearch(); }} placeholder="Search words or phrases" /><button onClick={() => void runSearch()} disabled={busy}>Find</button></div><p className="muted">{searchResults.length ? `${searchResults.length} matches (up to 100)` : "Search stays on this device."}</p><div className="panel-list">{searchResults.map((result, index) => <button key={index} className="result-entry" onClick={() => void openSearchResult(result)}><strong>{result.label}</strong><span>{result.excerpt}</span></button>)}</div></div>}
              {panel === "annotations" && <div className="panel-list">{[...highlights, ...notes].length ? [...highlights, ...notes].sort((a,b)=>a.createdAt-b.createdAt).map(item => <article className="saved-item" key={item.id}><button className="saved-item-main" onClick={() => void navigateToItem(item)}><span className="saved-type">{item.type === "highlight" ? "HIGHLIGHT" : "NOTE"}</span><span>{item.text}</span>{item.note && <small>{item.note}</small>}</button><button className="remove-item" onClick={() => void removeReaderItem(item)}>×</button></article>) : <p className="muted">No highlights or notes yet. Select text while reading to add one.</p>}</div>}
              {panel === "bookmarks" && <div className="panel-list">{bookmarks.length ? bookmarks.map(item => <article className="saved-item" key={item.id}><button className="saved-item-main" onClick={() => void navigateToItem(item)}><span className="saved-type">BOOKMARK</span><span>{item.text}</span><small>{new Date(item.createdAt).toLocaleString()}</small></button><button className="remove-item" onClick={() => void removeReaderItem(item)}>×</button></article>) : <p className="muted">No bookmarks yet. Tap the bookmark plus button while reading.</p>}</div>}
              {panel === "settings" && <div className="panel-content settings-form">
                <label>Font family<select value={prefs.fontFamily} onChange={event => void changePrefs("fontFamily", event.target.value)}>{FONT_OPTIONS.map(font => <option key={font} value={font}>{font}</option>)}</select></label>
                <label>Text size <span>{prefs.fontSize}px</span><input type="range" min="12" max="32" value={prefs.fontSize} onChange={event => void changePrefs("fontSize", Number(event.target.value))} /></label>
                <label>Line spacing <span>{prefs.lineHeight.toFixed(2)}</span><input type="range" min="1.2" max="2.2" step="0.05" value={prefs.lineHeight} onChange={event => void changePrefs("lineHeight", Number(event.target.value))} /></label>
                <label>Brightness <span>{prefs.brightness}%</span><input type="range" min="35" max="100" value={prefs.brightness} onChange={event => void changePrefs("brightness", Number(event.target.value))} /></label>
                <div className="setting-label">Page colour</div><div className="page-colors">{[{name:"White",bg:"#fffdf7",fg:"#292820"},{name:"Warm",bg:"#efe3ce",fg:"#40372c"},{name:"Dark",bg:"#22241f",fg:"#eee9df"}].map(color => <button key={color.name} className={prefs.pageColor === color.bg ? "page-color active" : "page-color"} onClick={() => { void changePrefs("pageColor", color.bg); void changePrefs("textColor", color.fg); }}><i style={{ background: color.bg, color: color.fg }}>Aa</i>{color.name}</button>)}</div>
                <label>Page layout<select value={prefs.flow} onChange={event => void changePrefs("flow", event.target.value as ReaderPrefs["flow"])}><option value="paginated">Page turn</option><option value="scrolled">Continuous scroll</option></select></label>
                <label>Text direction<select value={prefs.direction} onChange={event => void changePrefs("direction", event.target.value as ReaderPrefs["direction"])}><option value="auto">Automatic</option><option value="ltr">Left to right</option><option value="rtl">Right to left</option></select></label>
                <p className="muted">Typography controls affect EPUB text. PDF pages keep their original layout; brightness and reading appearance still apply.</p>
              </div>}
            </aside>
          </>}
        </section>
      ) : (
        <section className="library">
          <div className="hero"><p className="eyebrow">YOUR PERSONAL LIBRARY</p><h1>A little more room<br />for the things you read.</h1><p className="hero-copy">A calm place for your books, wherever you are.</p></div>
          {notice && <p className="notice" role="status">{notice}</p>}
          <div className="library-toolbar"><div className="library-heading"><div><h2>Your library</h2><span>{books.length} {books.length === 1 ? "book" : "books"}</span></div><input className="library-search" value={libraryQuery} onChange={event => setLibraryQuery(event.target.value)} placeholder="Search library" /></div><div className="library-actions"><button className="subtle-action" onClick={() => setShowFolderEditor(true)}>＋ Folder</button><button className="subtle-action" onClick={() => setSelectMode(value => !value)}>{selectMode ? "Done" : "Select"}</button><button className="subtle-action" onClick={() => void exportLibraryBackup()}>Backup</button><label className="subtle-action file-action">Restore<input type="file" accept="application/json,.json" onChange={event => { void importLibraryBackup(event.target.files?.[0]); event.currentTarget.value = ""; }} /></label></div></div>
          <nav className="folder-tabs"><button className={activeFolder === null ? "folder-tab active" : "folder-tab"} onClick={() => setActiveFolder(null)}>All books</button><button className={activeFolder === "__unfiled" ? "folder-tab active" : "folder-tab"} onClick={() => setActiveFolder("__unfiled")}>Unfiled</button>{folders.map(folder => <button key={folder.id} className={activeFolder === folder.id ? "folder-tab active" : "folder-tab"} onClick={() => setActiveFolder(folder.id)}>{folder.name}</button>)}</nav>
          {selectMode && selectedBooks.length > 0 && <div className="selection-bar"><span>{selectedBooks.length} selected</span><button onClick={() => void deleteSelectedBooks()}>Remove selected</button></div>}
          {filteredBooks.length === 0 ? <div className="empty-state"><div className="empty-icon">✳</div><h3>Your next read starts here.</h3><p>Add an EPUB or PDF from your device to begin.</p></div> : <div className="book-grid">{filteredBooks.map(book => <article className="book-card" key={book.id}>
            {selectMode && <label className="book-select"><input type="checkbox" checked={selectedBooks.includes(book.id)} onChange={() => toggleSelectedBook(book.id)} /> Select</label>}
            <button className={`cover ${book.format}`} onClick={() => selectMode ? toggleSelectedBook(book.id) : void openBook(book)} aria-label={"Open " + book.title}><span className="cover-kicker">GOODREADER EDITION</span><span className="cover-title">{book.title}</span><span className="cover-rule" /><span className="cover-type">{book.format.toUpperCase()}</span></button>
            <div className="book-meta"><button className="book-name" onClick={() => selectMode ? toggleSelectedBook(book.id) : void openBook(book)}>{book.title}</button><button className="delete-button" onClick={() => void removeBook(book.id).then(refresh)} aria-label={"Remove " + book.title}>×</button></div>
            {book.progressLabel && <p className="book-progress">{book.progressLabel}</p>}
            <select className="book-folder" value={book.folderId ?? ""} onChange={event => void changeFolder(book.id, event.target.value || null)} aria-label="Move book to folder"><option value="">Unfiled</option>{folders.map(folder => <option key={folder.id} value={folder.id}>{folder.name}</option>)}</select>
          </article>)}</div>}
          {showFolderEditor && <div className="modal-backdrop"><div className="modal-card"><h2>New folder</h2><input autoFocus value={folderName} onChange={event => setFolderName(event.target.value)} onKeyDown={event => { if (event.key === "Enter") createFolder(); }} placeholder="Folder name" /><div className="popover-actions"><button onClick={() => setShowFolderEditor(false)}>Cancel</button><button className="primary" onClick={createFolder}>Create</button></div></div></div>}
          <footer className="privacy-note">Your books, highlights and notes stay in this browser on this device. They are not uploaded to a server. Export a backup before clearing browser data.</footer>
        </section>
      )}
    </main>
  );
}
