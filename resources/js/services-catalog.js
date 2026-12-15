// Live filtering + pagination for the services catalogue (/services and the
// per-category pages). Progressive enhancement only: without JS the
// server-rendered grid, the category links and the default order all stand
// on their own. The chips are real category links — on /services this script
// intercepts them to filter in place instead of reloading the page. Card
// identity for the filter/sort comes from the data-* attributes
// service-card.twig stamps on the catalog variant (name, price, category,
// searchable text).
//
// Pagination is client-side over the server-rendered grid so search, chips
// and sorting keep working across the whole catalogue in one pass. The pager
// only appears when the filtered set is larger than one page.
const PAGE_SIZE = 30;

const grid = document.querySelector('[data-services-grid]');
const searchInput = document.querySelector('[data-service-search]');
const clearButton = document.querySelector('[data-service-search-clear]');
const sortSelect = document.querySelector('[data-service-sort]');
const countEl = document.getElementById('service-count');
const noResults = document.getElementById('services-no-results');
const noResultsText = document.getElementById('services-no-results-text');
const resetButton = document.getElementById('services-no-results-reset');
const pager = document.querySelector('[data-services-pager]');
const chips = [...document.querySelectorAll('[data-category-filter]')];

if (grid && searchInput) {
    const items = [...grid.querySelectorAll('[data-service-card]')];
    items.forEach((item, index) => {
        item.dataset.order = String(index);
    });

    let category = 'all';
    let page = 1;

    function setActiveChip(target) {
        for (const chip of chips) {
            const active = chip === target;
            chip.classList.toggle('chip-active', active);
            chip.setAttribute('aria-pressed', String(active));
        }
    }

    function apply() {
        const query = searchInput.value.trim().toLowerCase();
        // Walk the grid itself so the match order follows the current sort.
        const ordered = [...grid.querySelectorAll('[data-service-card]')];
        const matches = ordered.filter((item) => {
            const inCategory =
                category === 'all' || item.dataset.categoryId === category;
            const matchesQuery =
                query === '' || (item.dataset.search || '').includes(query);
            return inCategory && matchesQuery;
        });

        const pageCount = Math.max(1, Math.ceil(matches.length / PAGE_SIZE));
        if (page > pageCount) page = pageCount;
        const slice = new Set(
            matches.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE),
        );
        for (const item of items) {
            item.style.display = slice.has(item) ? '' : 'none';
        }

        if (countEl) {
            const filtering = query !== '' || category !== 'all';
            countEl.textContent = filtering
                ? `${matches.length}টি সার্ভিস দেখানো হচ্ছে`
                : `মোট ${items.length}টি সার্ভিস`;
        }

        clearButton?.classList.toggle('hidden', query === '');

        if (noResults) {
            const none = matches.length === 0;
            noResults.classList.toggle('hidden', !none);
            noResults.classList.toggle('flex', none);
            if (none && noResultsText) {
                noResultsText.textContent =
                    query !== ''
                        ? `“${searchInput.value.trim()}” খুঁজে কোনো মিল পাওয়া যায়নি।`
                        : 'এই ক্যাটাগরিতে কোনো সার্ভিস নেই।';
            }
        }

        renderPager(pageCount);
    }

    // Compact page list: every page up to seven, otherwise the first, the
    // last and a window around the current page, gaps marked with an ellipsis.
    function pageWindow(current, total) {
        if (total <= 7) {
            return Array.from({ length: total }, (_, i) => i + 1);
        }
        const pages = new Set([1, total]);
        for (let n = current - 2; n <= current + 2; n++) {
            if (n >= 1 && n <= total) pages.add(n);
        }
        const sorted = [...pages].sort((a, b) => a - b);
        const out = [];
        let prev = 0;
        for (const n of sorted) {
            if (prev && n - prev > 1) out.push('…');
            out.push(n);
            prev = n;
        }
        return out;
    }

    function renderPager(pageCount) {
        if (!pager) return;
        pager.replaceChildren();

        if (pageCount <= 1) {
            pager.classList.add('hidden');
            pager.classList.remove('flex');
            return;
        }

        pager.classList.remove('hidden');
        pager.classList.add('flex');

        const navButton = (text, icon, target, disabled) => {
            const btn = document.createElement('button');
            btn.type = 'button';
            btn.className = 'btn btn-ghost btn-sm';
            btn.innerHTML =
                `<svg class="h-4 w-4" aria-hidden="true"><use href="/assets/icons/lucide-sprite.svg#${icon}"></use></svg>` +
                `<span>${text}</span>`;
            btn.disabled = disabled;
            btn.setAttribute('aria-label', text);
            btn.addEventListener('click', () => goToPage(target));
            return btn;
        };

        pager.appendChild(navButton('আগের', 'chevron-left', page - 1, page <= 1));

        for (const entry of pageWindow(page, pageCount)) {
            if (entry === '…') {
                const span = document.createElement('span');
                span.className = 'px-1 text-neutral-400';
                span.setAttribute('aria-hidden', 'true');
                span.textContent = '…';
                pager.appendChild(span);
                continue;
            }
            const btn = document.createElement('button');
            btn.type = 'button';
            btn.className =
                'btn btn-sm ' + (entry === page ? 'btn-primary' : 'btn-ghost');
            btn.textContent = String(entry);
            btn.setAttribute('aria-label', `পৃষ্ঠা ${entry}`);
            if (entry === page) btn.setAttribute('aria-current', 'page');
            btn.addEventListener('click', () => goToPage(entry));
            pager.appendChild(btn);
        }

        pager.appendChild(
            navButton('পরের', 'chevron-right', page + 1, page >= pageCount),
        );
    }

    function goToPage(target) {
        page = target;
        apply();
        grid.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }

    function sortItems() {
        const mode = sortSelect?.value || 'default';
        const sorted = [...items];

        if (mode === 'name') {
            sorted.sort((a, b) =>
                (a.dataset.name || '').localeCompare(b.dataset.name || '', 'bn'),
            );
        } else if (mode === 'price-asc' || mode === 'price-desc') {
            const dir = mode === 'price-asc' ? 1 : -1;
            sorted.sort(
                (a, b) =>
                    dir *
                    ((parseFloat(a.dataset.price) || 0) -
                        (parseFloat(b.dataset.price) || 0)),
            );
        } else {
            sorted.sort((a, b) => Number(a.dataset.order) - Number(b.dataset.order));
        }

        for (const item of sorted) grid.appendChild(item);
    }

    function resetFilters() {
        searchInput.value = '';
        page = 1;
        if (category !== 'all') {
            category = 'all';
            setActiveChip(
                chips.find((chip) => chip.dataset.categoryFilter === 'all') || null,
            );
        }
        apply();
        searchInput.focus();
    }

    searchInput.addEventListener('input', () => {
        page = 1;
        apply();
    });
    searchInput.addEventListener('keydown', (event) => {
        if (event.key === 'Escape' && searchInput.value !== '') {
            searchInput.value = '';
            page = 1;
            apply();
        }
    });

    clearButton?.addEventListener('click', () => {
        searchInput.value = '';
        page = 1;
        apply();
        searchInput.focus();
    });

    sortSelect?.addEventListener('change', () => {
        page = 1;
        sortItems();
        apply();
    });

    for (const chip of chips) {
        chip.addEventListener('click', (event) => {
            event.preventDefault();
            category = chip.dataset.categoryFilter;
            page = 1;
            setActiveChip(chip);
            apply();
        });
    }

    resetButton?.addEventListener('click', resetFilters);

    apply();
}
