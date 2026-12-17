(function () {
    // 1. Slide-out left drawer
    const openBtn = document.getElementById('drawer-open-btn');
    const closeBtn = document.getElementById('drawer-close-btn');
    const drawer = document.getElementById('x-drawer');
    const backdrop = document.getElementById('x-drawer-backdrop');

    function openDrawer() {
        if (!drawer || !backdrop) return;
        drawer.classList.add('is-open');
        backdrop.classList.add('is-open');
        drawer.setAttribute('aria-hidden', 'false');
        if (openBtn) openBtn.setAttribute('aria-expanded', 'true');
        document.body.style.overflow = 'hidden';
    }

    function closeDrawer() {
        if (!drawer || !backdrop) return;
        drawer.classList.remove('is-open');
        backdrop.classList.remove('is-open');
        drawer.setAttribute('aria-hidden', 'true');
        if (openBtn) openBtn.setAttribute('aria-expanded', 'false');
        document.body.style.overflow = '';
    }

    if (openBtn) openBtn.addEventListener('click', openDrawer);
    if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
    if (backdrop) backdrop.addEventListener('click', closeDrawer);

    // 2. Compose Note Modal
    const openComposeBtn = document.getElementById('open-compose-btn');
    const closeComposeBtn = document.getElementById('close-compose-btn');
    const composeModal = document.getElementById('compose-modal');
    const composeBackdrop = document.getElementById('compose-backdrop');
    const visibilitySelect = document.getElementById('noteVisibility');
    const groupWrap = document.getElementById('noteGroupWrap');

    function openCompose() {
        if (!composeModal || !composeBackdrop) return;
        composeModal.classList.add('is-open');
        composeBackdrop.classList.add('is-open');
        composeModal.setAttribute('aria-hidden', 'false');
        document.body.style.overflow = 'hidden';
    }

    function closeCompose() {
        if (!composeModal || !composeBackdrop) return;
        composeModal.classList.remove('is-open');
        composeBackdrop.classList.remove('is-open');
        composeModal.setAttribute('aria-hidden', 'true');
        document.body.style.overflow = '';
    }

    if (openComposeBtn) openComposeBtn.addEventListener('click', openCompose);
    if (closeComposeBtn) closeComposeBtn.addEventListener('click', closeCompose);
    if (composeBackdrop) composeBackdrop.addEventListener('click', closeCompose);

    if (visibilitySelect && groupWrap) {
        const syncGroupField = () => {
            groupWrap.hidden = visibilitySelect.value !== 'GROUP';
        };
        visibilitySelect.addEventListener('change', syncGroupField);
        syncGroupField();
    }

    // 3. Separate Filter & Sort Popovers
    const popoverBtns = document.querySelectorAll('[data-popover-target]');
    const popovers = document.querySelectorAll('.tool-popover');

    function closeAllPopovers() {
        popovers.forEach((p) => { p.hidden = true; });
        popoverBtns.forEach((b) => {
            b.classList.remove('is-open');
            b.setAttribute('aria-expanded', 'false');
        });
    }

    popoverBtns.forEach((btn) => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const target = document.getElementById(btn.getAttribute('data-popover-target'));
            if (!target) return;
            const willOpen = target.hidden;
            closeAllPopovers();
            if (willOpen) {
                target.hidden = false;
                btn.classList.add('is-open');
                btn.setAttribute('aria-expanded', 'true');
            }
        });
    });

    popovers.forEach((p) => {
        p.addEventListener('click', (e) => e.stopPropagation());
    });

    document.addEventListener('click', closeAllPopovers);

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeDrawer();
            closeCompose();
            closeAllPopovers();
        }
    });
})();
