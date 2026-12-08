import { useEffect, useRef, useState } from "react";
import ePub, { type Book, type Rendition } from "epubjs";
import * as pdfjsLib from "pdfjs-dist";
import { getBooks, removeBook, saveBook, type BookRecord } from "./db";

pdfjsLib.GlobalWorkerOptions.workerSrc = new URL("pdfjs-dist/build/pdf.worker.min.mjs", import.meta.url).toString();

type ReaderState = { book: BookRecord; page: number; pages: number };

export default function App() {
  const [books, setBooks] = useState<BookRecord[]>([]);
  const [reader, setReader] = useState<ReaderState | null>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [dark, setDark] = useState(false);
  const epubHost = useRef<HTMLDivElement>(null);
  const pdfCanvas = useRef<HTMLCanvasElement>(null);
  const renditionRef = useRef<Rendition | null>(null);
  const epubBookRef = useRef<Book | null>(null);
  const pdfDocRef = useRef<pdfjsLib.PDFDocumentProxy | null>(null);

  async function refresh() {
    try { setBooks(await getBooks()); }
    catch { setNotice("This browser could not open local book storage."); }
  }

  useEffect(() => { void refresh(); }, []);

  async function importFiles(fileList: FileList | null) {
    if (!fileList?.length) return;
    setBusy(true);
    setNotice("");
    try {
      for (const file of Array.from(fileList)) {
        const ext = file.name.split(".").pop()?.toLowerCase();
        if (ext !== "epub" && ext !== "pdf") {
          setNotice("Only EPUB and PDF files are supported in this first web build.");
          continue;
        }
        const data = await file.arrayBuffer();
        const now = Date.now();
        await saveBook({
          id: crypto.randomUUID(),
          title: file.name.replace(/\.(epub|pdf)$/i, ""),
          fileName: file.name,
          format: ext,
          data,
          addedAt: now,
          lastOpenedAt: now
        });
      }
      await refresh();
    } catch (error) {
      setNotice(error instanceof Error ? error.message : "Import failed.");
    } finally { setBusy(false); }
  }

  async function openBook(book: BookRecord) {
    setNotice("");
    setReader({ book, page: 1, pages: 1 });
    await saveBook({ ...book, lastOpenedAt: Date.now() });
  }

  async function renderPdf(book: BookRecord, pageNumber: number) {
    if (!pdfCanvas.current) return;
    const doc = pdfDocRef.current ?? await pdfjsLib.getDocument({ data: book.data.slice(0) }).promise;
    pdfDocRef.current = doc;
    const page = await doc.getPage(pageNumber);
    const viewport = page.getViewport({ scale: Math.min(1.8, (window.innerWidth - 48) / page.getViewport({ scale: 1 }).width) });
    const canvas = pdfCanvas.current;
    const context = canvas.getContext("2d");
    if (!context) return;
    canvas.width = viewport.width;
    canvas.height = viewport.height;
    await page.render({ canvasContext: context, canvas, viewport }).promise;
    setReader({ book, page: pageNumber, pages: doc.numPages });
  }

  useEffect(() => {
    if (!reader || reader.book.format !== "pdf" || !pdfCanvas.current) return;
    void renderPdf(reader.book, reader.page).catch(() => setNotice("Could not render this PDF."));
  }, [reader?.book.id, reader?.page]);

  useEffect(() => {
    if (!reader || reader.book.format !== "epub" || !epubHost.current) return;
    const book = ePub(reader.book.data.slice(0));
    const rendition = book.renderTo(epubHost.current, { width: "100%", height: "100%", spread: "none", flow: "paginated" });
    epubBookRef.current = book;
    renditionRef.current = rendition;
    void rendition.display();
    return () => {
      rendition.destroy();
      book.destroy();
      renditionRef.current = null;
      epubBookRef.current = null;
    };
  }, [reader?.book.id]);

  async function turn(delta: number) {
    if (!reader) return;
    if (reader.book.format === "epub") {
      if (delta > 0) await renditionRef.current?.next();
      else await renditionRef.current?.prev();
    } else {
      const next = Math.max(1, Math.min(reader.pages, reader.page + delta));
      if (next !== reader.page) setReader({ ...reader, page: next });
    }
  }

  async function deleteBook(id: string) {
    await removeBook(id);
    await refresh();
  }

  function closeReader() {
    renditionRef.current?.destroy();
    epubBookRef.current?.destroy();
    pdfDocRef.current?.destroy();
    renditionRef.current = null;
    epubBookRef.current = null;
    pdfDocRef.current = null;
    setReader(null);
  }

  return (
    <main className={dark ? "app dark" : "app"}>
      <header className="topbar">
        <button className="brand" onClick={closeReader} aria-label="GoodReader home">
          <span className="brand-mark">G</span><span>GoodReader</span>
        </button>
        <div className="top-actions">
          <button className="icon-button" onClick={() => setDark(!dark)} aria-label="Toggle theme">{dark ? "☼" : "☾"}</button>
          <label className="import-button">
            <span>{busy ? "Importing…" : "+ Add books"}</span>
            <input type="file" accept=".epub,.pdf,application/epub+zip,application/pdf" multiple disabled={busy} onChange={event => { void importFiles(event.target.files); event.currentTarget.value = ""; }} />
          </label>
        </div>
      </header>

      {reader ? (
        <section className="reader">
          <div className="reader-toolbar">
            <button className="text-button" onClick={closeReader}>← Library</button>
            <div className="reader-title">{reader.book.title}</div>
            <div className="reader-format">{reader.book.format.toUpperCase()}</div>
          </div>
          <div className="reading-stage">
            {reader.book.format === "epub" ? <div className="epub-frame" ref={epubHost} /> : <canvas className="pdf-canvas" ref={pdfCanvas} />}
          </div>
          <div className="reader-controls">
            <button className="round-button" onClick={() => void turn(-1)} aria-label="Previous page">‹</button>
            <span>{reader.book.format === "pdf" ? `Page ${reader.page} of ${reader.pages}` : "EPUB reader"}</span>
            <button className="round-button" onClick={() => void turn(1)} aria-label="Next page">›</button>
          </div>
        </section>
      ) : (
        <section className="library">
          <div className="hero">
            <p className="eyebrow">YOUR PERSONAL LIBRARY</p>
            <h1>A little more room<br />for the things you read.</h1>
            <p className="hero-copy">A calm place for your books, wherever you are.</p>
          </div>
          {notice && <p className="notice">{notice}</p>}
          <div className="section-heading">
            <div><h2>Your library</h2><span>{books.length} {books.length === 1 ? "book" : "books"}</span></div>
            <label className="subtle-import">Import files<input type="file" accept=".epub,.pdf" multiple onChange={event => { void importFiles(event.target.files); event.currentTarget.value = ""; }} /></label>
          </div>
          {books.length === 0 ? (
            <div className="empty-state"><div className="empty-icon">✳</div><h3>Your next read starts here.</h3><p>Add an EPUB or PDF from your device to begin.</p></div>
          ) : (
            <div className="book-grid">
              {books.map(book => (
                <article className="book-card" key={book.id}>
                  <button className={"cover " + book.format} onClick={() => void openBook(book)} aria-label={"Open " + book.title}>
                    <span className="cover-kicker">GOODREADER EDITION</span><span className="cover-title">{book.title}</span><span className="cover-rule" /><span className="cover-type">{book.format.toUpperCase()}</span>
                  </button>
                  <div className="book-meta"><button className="book-name" onClick={() => void openBook(book)}>{book.title}</button><button className="delete-button" onClick={() => void deleteBook(book.id)} aria-label={"Remove " + book.title}>×</button></div>
                </article>
              ))}
            </div>
          )}
          <footer className="privacy-note">Your books stay in this browser on this device. They are not uploaded to a server.</footer>
        </section>
      )}
    </main>
  );
}