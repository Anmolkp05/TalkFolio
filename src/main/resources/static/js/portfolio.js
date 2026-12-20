/*
 * TalkFolio portfolio interactions. Plain JavaScript, no libraries, about 4 KB.
 * Everything here is optional polish: the page is fully readable without JS.
 *  - scroll progress bar
 *  - fade / blur-to-sharp reveals as sections enter the screen
 *  - animated dot-wave artwork in the hero (canvas)
 *  - text "scramble" on hover for nav links and buttons
 *  - Motion on/off toggle (remembered), respects the OS "reduce motion" setting
 *  - mobile menu + highlighting the current section in the nav
 */
(() => {
    const root = document.documentElement;
    const reduceOS = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const saved = localStorage.getItem("motion");
    let motion = saved ? saved === "on" : !reduceOS;

    root.classList.add("js");
    const applyMotion = () => {
        root.classList.toggle("motion", motion);
        const btn = document.querySelector(".motion-toggle");
        if (btn) {
            btn.setAttribute("aria-pressed", String(motion));
            btn.querySelector(".motion-label").textContent = motion ? "Motion on" : "Motion off";
        }
        if (!motion) document.querySelectorAll(".reveal, .reveal-blur").forEach(el => el.classList.add("in"));
    };

    document.addEventListener("DOMContentLoaded", () => {
        applyMotion();

        document.querySelector(".motion-toggle")?.addEventListener("click", () => {
            motion = !motion;
            localStorage.setItem("motion", motion ? "on" : "off");
            applyMotion();
        });

        // ---- Reveal on scroll ----
        const io = new IntersectionObserver(entries => {
            entries.forEach(e => {
                if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); }
            });
        }, { threshold: 0.15, rootMargin: "0px 0px -8% 0px" });
        document.querySelectorAll(".reveal, .reveal-blur").forEach(el => io.observe(el));

        // ---- Scroll progress bar ----
        const bar = document.querySelector(".progress span");
        const onScroll = () => {
            const max = document.documentElement.scrollHeight - innerHeight;
            bar.style.transform = `scaleX(${max > 0 ? scrollY / max : 0})`;
        };
        addEventListener("scroll", onScroll, { passive: true });
        onScroll();

        // ---- Mobile menu ----
        const nav = document.querySelector(".nav");
        const toggle = document.querySelector(".nav-toggle");
        toggle?.addEventListener("click", () => {
            const open = nav.classList.toggle("open");
            toggle.setAttribute("aria-expanded", String(open));
        });
        document.querySelectorAll(".nav-links a").forEach(a => a.addEventListener("click", () => {
            nav.classList.remove("open");
            toggle?.setAttribute("aria-expanded", "false");
        }));

        // ---- Highlight the section you're reading ----
        const links = [...document.querySelectorAll(".nav-links a")];
        const spy = new IntersectionObserver(entries => {
            entries.forEach(e => {
                if (!e.isIntersecting) return;
                links.forEach(l => l.classList.toggle("active", l.getAttribute("href") === "#" + e.target.id));
            });
        }, { rootMargin: "-45% 0px -50% 0px" });
        links.forEach(l => { const s = document.querySelector(l.getAttribute("href")); if (s) spy.observe(s); });

        // ---- Text scramble on hover ----
        const glyphs = "ABCDEFGHIJKLMNOPQRSTUVWXYZ/—·01";
        document.querySelectorAll("[data-scramble]").forEach(el => {
            const original = el.textContent;
            let frame = 0, timer = null;
            el.closest("a")?.addEventListener("mouseenter", () => {
                if (!motion) return;
                clearInterval(timer); frame = 0;
                timer = setInterval(() => {
                    el.textContent = original.split("").map((ch, i) =>
                        ch === " " || i < frame ? ch : glyphs[Math.floor(Math.random() * glyphs.length)]).join("");
                    if (++frame > original.length) { clearInterval(timer); el.textContent = original; }
                }, 28);
            });
        });

        // ---- Hero dot-wave artwork ----
        const canvas = document.getElementById("dots");
        if (canvas) {
            const ctx = canvas.getContext("2d");
            let w = 0, h = 0, t = 0;
            const resize = () => {
                const dpr = Math.min(devicePixelRatio || 1, 2);
                w = canvas.clientWidth; h = canvas.clientHeight;
                canvas.width = w * dpr; canvas.height = h * dpr;
                ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
            };
            const css = getComputedStyle(document.documentElement);
            const accentRgb = css.getPropertyValue("--accent-rgb").trim() || "255,122,61";
            const textRgb = css.getPropertyValue("--text-rgb").trim() || "240,234,220";
            const draw = () => {
                ctx.clearRect(0, 0, w, h);
                const gap = 14, cols = Math.floor(w / gap), rows = Math.floor(h / gap);
                const ox = (w - cols * gap) / 2, oy = (h - rows * gap) / 2;
                for (let y = 0; y <= rows; y++) {
                    for (let x = 0; x <= cols; x++) {
                        const nx = x / cols - .5, ny = y / rows - .5;
                        const dist = Math.sqrt(nx * nx + ny * ny);
                        const fade = Math.max(0, 1 - dist * 1.9);          // round, soft-edged shape
                        if (fade <= 0) continue;
                        const wave = Math.sin(x * .35 + t) * Math.cos(y * .3 + t * .8);
                        const px = ox + x * gap, py = oy + y * gap + wave * 5;
                        const warm = wave > .55;                             // a few orange "hot" dots
                        ctx.fillStyle = warm ? `rgba(${accentRgb},${.9 * fade})` : `rgba(${textRgb},${.55 * fade})`;
                        ctx.beginPath(); ctx.arc(px, py, warm ? 1.4 : 1, 0, Math.PI * 2); ctx.fill();
                    }
                }
            };
            const loop = () => { if (motion) { t += .018; draw(); } requestAnimationFrame(loop); };
            addEventListener("resize", () => { resize(); draw(); });
            resize(); draw(); loop();
        }
    });
})();
