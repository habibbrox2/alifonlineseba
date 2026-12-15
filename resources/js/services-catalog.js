// Live filtering for the services catalogue (/services and the per-category
// pages). Progressive enhancement only: without JS the server-rendered grid,
// the category links and the default order all stand on their own. The chips
// are real category links — on /services this script intercepts them to
// filter in place instead of reloading the page. Card identity for the
// filter/sort comes from the data-* attributes service-card.twig stamps on
// the catalog variant (name, price, category, searchable text).
const grid = document.querySelector('[data-services-grid]');
const searchInput = document.querySelector('[data-service-search]');
const clearButton = document.querySelector('[data-service-search-clear]');
const sortSelect = document.querySelector('[data-service-sort]');
const countEl = document.getElementById('service-count');
const noResults = document.getElementById('services-no-results');
const noResultsText = document.getElementById('services-no-results-text');
const resetButton = document.getElementById('services-no-results-reset');
const chips = [...document.querySelectorAll('[data-category-filter]')];

if (grid && searchInput) {
    const items = [...grid.querySelectorAll('[data-service-card]')];
    items.forEach((item, index) => {
        item.dataset.order = String(index);
    });

    let category = 'all';

    function setActiveChip(target) {
        for (const chip of chips) {
            const active = chip === target;
            chip.classList.toggle('chip-active', active);
            chip.setAttribute('aria-pressed', String(active));
        }
    }

    function apply() {
        const query = searchInput.value.trim().toLowerCase();
        let visible = 0;

        for (const item of items) {
            const inCategory =
                category === 'all' || item.dataset.categoryId === category;
            const matches =
                query === '' || (item.dataset.search || '').includes(query);
            const show = inCategory && matches;
            item.style.display = show ? '' : 'none';
            if (show) visible += 1;
        }

        if (countEl) {
            const filtering = query !== '' || category !== 'all';
            countEl.textContent = filtering
                ? `${visible}টি সার্ভিস দেখানো হচ্ছে`
                : `মোট ${items.length}টি সার্ভিস`;
        }

        clearButton?.classList.toggle('hidden', query === '');

        if (noResults) {
            const none = visible === 0;
            noResults.classList.toggle('hidden', !none);
            noResults.classList.toggle('flex', none);
            if (none && noResultsText) {
                noResultsText.textContent =
                    query !== ''
                        ? `“${searchInput.value.trim()}” খুঁজে কোনো মিল পাওয়া যায়নি।`
                        : 'এই ক্যাটাগরিতে কোনো সার্ভিস নেই।';
            }
        }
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
        if (category !== 'all') {
            category = 'all';
            setActiveChip(
                chips.find((chip) => chip.dataset.categoryFilter === 'all') || null,
            );
        }
        apply();
        searchInput.focus();
    }

    searchInput.addEventListener('input', apply);
    searchInput.addEventListener('keydown', (event) => {
        if (event.key === 'Escape' && searchInput.value !== '') {
            searchInput.value = '';
            apply();
        }
    });

    clearButton?.addEventListener('click', () => {
        searchInput.value = '';
        apply();
        searchInput.focus();
    });

    sortSelect?.addEventListener('change', sortItems);

    for (const chip of chips) {
        chip.addEventListener('click', (event) => {
            event.preventDefault();
            category = chip.dataset.categoryFilter;
            setActiveChip(chip);
            apply();
        });
    }

    resetButton?.addEventListener('click', resetFilters);

    apply();
}
