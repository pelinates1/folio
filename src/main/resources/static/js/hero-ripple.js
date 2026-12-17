(function () {
    const banner = document.querySelector('.wa-hero-banner');
    const canvas = document.getElementById('hero-ripple-canvas');
    if (!banner || !canvas) return;

    const prefersReduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (prefersReduced) return;

    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    const docTypes = ['PDF', 'NOT', 'DOC', 'ARŞİV'];
    const ripples = [];
    const pointer = { x: -999, y: -999, active: false, lastRippleX: -999, lastRippleY: -999 };

    let width = 800;
    let height = 380;
    let dpr = Math.min(window.devicePixelRatio || 1, 2);
    let gridIcons = [];
    let autoTick = 0;

    function initGrid() {
        gridIcons = [];
        const cols = Math.max(6, Math.floor(width / 92));
        const rows = Math.max(3, Math.floor(height / 86));
        const stepX = width / cols;
        const stepY = height / rows;
        let idx = 0;

        for (let r = 0; r < rows; r++) {
            for (let c = 0; c < cols; c++) {
                gridIcons.push({
                    x: (c + 0.5) * stepX + (r % 2 === 0 ? -10 : 10),
                    y: (r + 0.5) * stepY,
                    label: docTypes[idx++ % docTypes.length],
                    glow: 0.05
                });
            }
        }
    }

    function resize() {
        const rect = banner.getBoundingClientRect();
        width = Math.max(300, Math.floor(rect.width));
        height = Math.max(260, Math.floor(rect.height));
        dpr = Math.min(window.devicePixelRatio || 1, 2);
        canvas.width = width * dpr;
        canvas.height = height * dpr;
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
        initGrid();
    }

    function addRipple(x, y, strong) {
        ripples.push({
            x,
            y,
            r: strong ? 12 : 6,
            maxR: strong ? 210 : 135,
            speed: strong ? 2.5 : 1.9,
            alpha: strong ? 0.62 : 0.42
        });
        if (ripples.length > 28) {
            ripples.shift();
        }
    }

    function drawMiniDoc(x, y, label, alpha, scale) {
        if (alpha <= 0.02) return;
        ctx.save();
        ctx.translate(x, y);
        ctx.scale(scale, scale);
        ctx.globalAlpha = Math.min(1, alpha);

        const w = 34;
        const h = 40;
        const fold = 8;

        ctx.beginPath();
        ctx.moveTo(-w / 2, -h / 2);
        ctx.lineTo(w / 2 - fold, -h / 2);
        ctx.lineTo(w / 2, -h / 2 + fold);
        ctx.lineTo(w / 2, h / 2);
        ctx.lineTo(-w / 2, h / 2);
        ctx.closePath();
        ctx.fillStyle = 'rgba(255, 255, 255, 0.14)';
        ctx.fill();
        ctx.strokeStyle = 'rgba(237, 233, 254, 0.72)';
        ctx.lineWidth = 1.2;
        ctx.stroke();

        ctx.beginPath();
        ctx.moveTo(w / 2 - fold, -h / 2);
        ctx.lineTo(w / 2 - fold, -h / 2 + fold);
        ctx.lineTo(w / 2, -h / 2 + fold);
        ctx.strokeStyle = 'rgba(237, 233, 254, 0.52)';
        ctx.stroke();

        ctx.fillStyle = '#ffffff';
        ctx.font = '700 9px system-ui, -apple-system, sans-serif';
        ctx.textAlign = 'center';
        ctx.textBaseline = 'middle';
        ctx.fillText(label, 0, 5);

        ctx.restore();
    }

    banner.addEventListener('pointermove', (e) => {
        const rect = banner.getBoundingClientRect();
        pointer.x = e.clientX - rect.left;
        pointer.y = e.clientY - rect.top;
        pointer.active = true;

        const dx = pointer.x - pointer.lastRippleX;
        const dy = pointer.y - pointer.lastRippleY;
        if (dx * dx + dy * dy > 820) {
            addRipple(pointer.x, pointer.y, false);
            pointer.lastRippleX = pointer.x;
            pointer.lastRippleY = pointer.y;
        }
    });

    banner.addEventListener('pointerdown', (e) => {
        const rect = banner.getBoundingClientRect();
        const x = e.clientX - rect.left;
        const y = e.clientY - rect.top;
        pointer.x = x;
        pointer.y = y;
        pointer.active = true;
        addRipple(x, y, true);
    });

    banner.addEventListener('pointerleave', () => {
        pointer.active = false;
    });

    function animate() {
        ctx.clearRect(0, 0, width, height);
        autoTick++;

        if (!pointer.active && autoTick % 110 === 0) {
            addRipple(width * (0.2 + Math.random() * 0.65), height * (0.2 + Math.random() * 0.6), false);
        }

        for (let i = ripples.length - 1; i >= 0; i--) {
            const rp = ripples[i];
            rp.r += rp.speed;
            const progress = rp.r / rp.maxR;
            const curAlpha = rp.alpha * (1 - progress);

            if (progress >= 1) {
                ripples.splice(i, 1);
                continue;
            }

            ctx.beginPath();
            ctx.arc(rp.x, rp.y, rp.r, 0, Math.PI * 2);
            ctx.strokeStyle = 'rgba(237, 233, 254, ' + curAlpha.toFixed(3) + ')';
            ctx.lineWidth = 2 * (1 - progress) + 0.6;
            ctx.stroke();

            if (rp.r > 24) {
                ctx.beginPath();
                ctx.arc(rp.x, rp.y, rp.r - 15, 0, Math.PI * 2);
                ctx.strokeStyle = 'rgba(196, 181, 253, ' + (curAlpha * 0.52).toFixed(3) + ')';
                ctx.lineWidth = 1;
                ctx.stroke();
            }
        }

        for (const item of gridIcons) {
            let targetGlow = 0.05;
            for (const rp of ripples) {
                const d = Math.hypot(item.x - rp.x, item.y - rp.y);
                const waveDist = Math.abs(d - rp.r);
                if (waveDist < 40) {
                    const boost = (1 - waveDist / 40) * (1 - rp.r / rp.maxR) * 0.9;
                    if (boost > targetGlow) targetGlow = boost;
                }
            }
            if (pointer.active) {
                const pd = Math.hypot(item.x - pointer.x, item.y - pointer.y);
                if (pd < 85) {
                    targetGlow = Math.max(targetGlow, (1 - pd / 85) * 0.72);
                }
            }
            item.glow += (targetGlow - item.glow) * 0.14;
            drawMiniDoc(item.x, item.y - item.glow * 6, item.label, item.glow, 0.86 + item.glow * 0.24);
        }

        requestAnimationFrame(animate);
    }

    window.addEventListener('resize', resize);
    resize();
    addRipple(width * 0.45, height * 0.5, true);
    requestAnimationFrame(animate);
})();

// Infinite-loop swipeable fan-out card deck
(function () {
    const carousel = document.getElementById('fan-carousel');
    if (!carousel) return;

    const cards = Array.from(carousel.querySelectorAll('.fan-card'));
    const dots = Array.from(carousel.querySelectorAll('.fan-dot'));
    const deck = carousel.querySelector('.fan-deck');
    if (cards.length < 3) return;

    let active = 0;
    let startX = null;

    function render() {
        const total = cards.length;
        const leftIdx = (active - 1 + total) % total;
        const rightIdx = (active + 1) % total;

        cards.forEach((card, idx) => {
            card.classList.remove('pos-center', 'pos-left', 'pos-right');
            if (idx === active) card.classList.add('pos-center');
            else if (idx === leftIdx) card.classList.add('pos-left');
            else if (idx === rightIdx) card.classList.add('pos-right');
        });

        dots.forEach((dot, idx) => {
            dot.classList.toggle('active', idx === active);
        });
    }

    function step(delta) {
        active = (active + delta + cards.length) % cards.length;
        render();
    }

    cards.forEach((card, idx) => {
        card.addEventListener('click', () => {
            if (idx !== active) {
                active = idx;
                render();
            }
        });
    });

    dots.forEach((dot, idx) => {
        dot.addEventListener('click', () => {
            active = idx;
            render();
        });
    });

    if (deck) {
        deck.addEventListener('pointerdown', (e) => {
            startX = e.clientX;
        });
        deck.addEventListener('pointerup', (e) => {
            if (startX === null) return;
            const diff = e.clientX - startX;
            startX = null;
            if (Math.abs(diff) > 36) {
                step(diff < 0 ? 1 : -1);
            }
        });
        deck.addEventListener('pointercancel', () => {
            startX = null;
        });
    }

    render();
})();
