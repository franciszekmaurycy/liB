const STATUS_ORDER = ['UNREAD', 'READING', 'READ'];
const STATUS_LABELS = {
    UNREAD: 'czeka w bibliotece',
    READING: 'w trakcie',
    READ: 'przeczytana',
};

const state = {
    allBooks: [],
    books: [],
    status: 'all',
    query: '',
    model: 'cosine',
    selectedId: null,
};

const els = {
    stats: document.getElementById('stats'),
    visibleCount: document.getElementById('visible-count'),
    bookList: document.getElementById('book-list'),
    selectedBook: document.getElementById('selected-book'),
    similarList: document.getElementById('similar-list'),
    nextList: document.getElementById('next-list'),
    similarModel: document.getElementById('similar-model'),
    nextModel: document.getElementById('next-model'),
    search: document.getElementById('search'),
    addForm: document.getElementById('add-book-form'),
    addPanel: document.getElementById('add-book-panel'),
    addError: document.getElementById('add-book-error'),
};

async function api(path, options) {
    const res = await fetch(path, options);
    if (!res.ok) {
        throw new Error(`HTTP ${res.status}`);
    }
    return res.json();
}

function coverUrl(book) {
    return book.coverFile ? `/covers/${encodeURIComponent(book.coverFile)}` : '';
}

function bookMeta(book) {
    return [book.author, book.year].filter(Boolean).join(' · ');
}

function nextStatus(current) {
    const idx = STATUS_ORDER.indexOf(current);
    return STATUS_ORDER[(idx + 1) % STATUS_ORDER.length];
}

function renderStats() {
    const total = state.allBooks.length;
    const read = state.allBooks.filter(b => b.status === 'READ').length;
    const reading = state.allBooks.filter(b => b.status === 'READING').length;
    els.stats.textContent = `${total} książek · ${read} przeczytanych · ${reading} w trakcie`;
    els.visibleCount.textContent = `${state.books.length}`;
    els.similarModel.textContent = state.model;
    els.nextModel.textContent = state.model;
}

function renderBooks() {
    if (state.books.length === 0) {
        els.bookList.innerHTML = '<div class="empty">brak pasujących książek</div>';
        return;
    }

    els.bookList.innerHTML = '';
    for (const book of state.books) {
        const row = document.createElement('div');
        row.className = 'book-row' + (book.id === state.selectedId ? ' selected' : '');
        row.dataset.id = book.id;
        row.onclick = () => {
            if (window.getSelection().toString()) return;
            selectBook(book.id);
        };

        const img = document.createElement('img');
        img.className = 'cover';
        img.src = coverUrl(book);
        img.alt = '';
        img.loading = 'lazy';

        const info = document.createElement('div');
        info.className = 'book-info';
        info.innerHTML = '<div class="book-title"></div><div class="book-sub"></div>';
        info.querySelector('.book-title').textContent = book.title;
        info.querySelector('.book-sub').textContent = bookMeta(book);

        const btn = document.createElement('button');
        btn.className = `status-btn status-${book.status.toLowerCase()}`;
        btn.textContent = STATUS_LABELS[book.status];
        btn.onclick = (event) => {
            event.stopPropagation();
            setStatus(book, nextStatus(book.status));
        };

        row.append(img, info, btn);
        els.bookList.appendChild(row);
    }
}

function renderRecommendations(container, items) {
    if (!items.length) {
        container.innerHTML = '<div class="empty">brak rekomendacji</div>';
        return;
    }

    container.innerHTML = '';
    for (const rec of items) {
        const row = document.createElement('div');
        row.className = 'reco-row';
        row.onclick = () => selectBook(rec.book.id);

        const img = document.createElement('img');
        img.className = 'cover';
        img.src = coverUrl(rec.book);
        img.alt = '';
        img.loading = 'lazy';

        const info = document.createElement('div');
        info.className = 'book-info';
        info.innerHTML = '<div class="book-title"></div><div class="book-sub"></div>';
        info.querySelector('.book-title').textContent = rec.book.title;
        info.querySelector('.book-sub').textContent = bookMeta(rec.book);

        const score = document.createElement('span');
        score.className = 'score';
        score.textContent = rec.score.toFixed(2);

        row.append(img, info, score);
        container.appendChild(row);
    }
}

function renderSelectedBook() {
    const book = state.allBooks.find(b => b.id === state.selectedId);
    if (!book) {
        els.selectedBook.innerHTML = '<div class="empty">wybierz książkę z listy</div>';
        els.similarList.innerHTML = '';
        return;
    }

    els.selectedBook.innerHTML = '';
    const img = document.createElement('img');
    img.className = 'cover cover-lg';
    img.src = coverUrl(book);
    img.alt = '';

    const info = document.createElement('div');
    info.className = 'book-info';
    info.innerHTML = '<div class="book-title"></div><div class="book-sub"></div>';
    info.querySelector('.book-title').textContent = book.title;
    info.querySelector('.book-sub').textContent = [book.author, book.year, STATUS_LABELS[book.status]]
        .filter(Boolean)
        .join(' · ');

    els.selectedBook.append(img, info);
}

function applyFilter() {
    const q = state.query.trim().toLowerCase();
    state.books = state.allBooks.filter(book => {
        const statusOk = state.status === 'all' || book.status === state.status;
        const queryOk = !q || book.title.toLowerCase().includes(q) || book.author.toLowerCase().includes(q);
        return statusOk && queryOk;
    });

    if (!state.books.some(b => b.id === state.selectedId)) {
        state.selectedId = state.books.length ? state.books[0].id : null;
    }

    renderStats();
    renderBooks();
    renderSelectedBook();
}

async function loadAllBooks() {
    state.allBooks = await api('/api/books');
    applyFilter();
}

async function loadSimilar() {
    if (state.selectedId === null) {
        return;
    }
    const items = await api(`/api/books/${state.selectedId}/similar?model=${state.model}&limit=5`);
    renderRecommendations(els.similarList, items);
}

async function loadNextReads() {
    const items = await api(`/api/recommendations/next?model=${state.model}&limit=5`);
    renderRecommendations(els.nextList, items);
}

async function selectBook(id) {
    state.selectedId = id;
    els.bookList.querySelectorAll('.book-row').forEach(row => {
        row.classList.toggle('selected', Number(row.dataset.id) === id);
    });
    renderSelectedBook();
    await loadSimilar();
}

async function setStatus(book, status) {
    const updated = await api(`/api/books/${book.id}/status`, {
        method: 'PATCH',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status }),
    });
    state.allBooks = state.allBooks.map(b => (b.id === updated.id ? updated : b));
    applyFilter();
    await loadNextReads();
}

document.querySelectorAll('[data-status]').forEach(btn => {
    btn.addEventListener('click', async () => {
        document.querySelectorAll('[data-status]').forEach(b => b.classList.remove('active'));
        btn.classList.add('active');
        state.status = btn.dataset.status;
        applyFilter();
        await loadSimilar();
    });
});

document.querySelectorAll('[data-model]').forEach(btn => {
    btn.addEventListener('click', async () => {
        document.querySelectorAll('[data-model]').forEach(b => b.classList.remove('active'));
        btn.classList.add('active');
        state.model = btn.dataset.model;
        renderStats();
        await Promise.all([loadSimilar(), loadNextReads()]);
    });
});

els.search.addEventListener('input', () => {
    state.query = els.search.value;
    applyFilter();
    loadSimilar();
});

els.addForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    els.addError.textContent = '';

    const data = new FormData(els.addForm);
    const yearRaw = String(data.get('year') || '').trim();
    const tagsRaw = String(data.get('tags') || '');
    const payload = {
        title: String(data.get('title') || ''),
        author: String(data.get('author') || ''),
        school: String(data.get('school') || ''),
        year: yearRaw ? Number(yearRaw) : null,
        publisher: String(data.get('publisher') || ''),
        status: String(data.get('status') || 'UNREAD'),
        tags: tagsRaw.split(',').map(t => t.trim()).filter(Boolean),
    };

    try {
        const created = await api('/api/books', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload),
        });
        state.allBooks = [...state.allBooks, created];
        state.selectedId = created.id;
        els.addForm.reset();
        els.addPanel.open = false;
        applyFilter();
        await Promise.all([loadSimilar(), loadNextReads()]);
    } catch (err) {
        els.addError.textContent = 'Nie udało się dodać pozycji (sprawdź wymagane pola).';
    }
});

const INTERSTITIAL_KEY = 'hareco_interstitial_dismissed';

function initInterstitial() {
    const overlay = document.getElementById('hareco-interstitial');
    const continueBtn = document.getElementById('continue-lib-btn');
    const reopenBtn = document.getElementById('open-hareco-banner');
    if (!overlay) return;

    const show = () => {
        overlay.classList.remove('is-hidden');
        document.body.classList.add('interstitial-open');
    };

    const hide = () => {
        overlay.classList.add('is-hidden');
        document.body.classList.remove('interstitial-open');
        try {
            sessionStorage.setItem(INTERSTITIAL_KEY, '1');
        } catch (_) {}
    };

    let dismissed = false;
    try {
        dismissed = sessionStorage.getItem(INTERSTITIAL_KEY) === '1';
    } catch (_) {}

    if (dismissed) {
        overlay.classList.add('is-hidden');
    } else {
        show();
    }

    if (continueBtn) continueBtn.addEventListener('click', hide);
    if (reopenBtn) reopenBtn.addEventListener('click', show);
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && !overlay.classList.contains('is-hidden')) {
            hide();
        }
    });
}

async function init() {
    initInterstitial();
    await loadAllBooks();
    await Promise.all([loadSimilar(), loadNextReads()]);
}

init();
