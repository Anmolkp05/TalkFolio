/*
 * TalkFolio portfolio interactions. Plain JavaScript, no libraries, about 4 KB.
 * Everything here is optional polish: the page is fully readable without JS.
 *  - scroll progress bar
 *  - fade / blur-to-sharp reveals as sections enter the screen
 *  - animated dot-wave artwork in the hero (canvas)
 *  - text "scramble" on hover for nav links and buttons
 *  - Motion on/off toggle (remembered), respects the OS "reduce motion" setting
 *  - mobile menu + highlighting the current section in the nav
 *  - hero intro sequence, self-drawing section lines, count-up numbers,
 *    chips that pop in, 3D tilt + spotlight on cards, magnetic buttons,
 *    a cursor ring (mouse only) and a skills marquee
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
        if (!motion) {
            document.querySelectorAll(".reveal, .reveal-blur, .section-head, [data-stagger]").forEach(el => el.classList.add("in"));
            document.querySelector(".cursor")?.classList.remove("show");
        }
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
        document.querySelectorAll(".reveal, .reveal-blur, .section-head, [data-stagger]").forEach(el => io.observe(el));

        // ---- Hero intro: each piece gets its delay, then everything starts together ----
        document.querySelectorAll("[data-intro]").forEach(el => el.style.setProperty("--d", el.dataset.intro));
        requestAnimationFrame(() => requestAnimationFrame(() => root.classList.add("loaded")));

        // ---- Chips: give each one its place in the queue ----
        document.querySelectorAll("[data-stagger]").forEach(list =>
            [...list.children].forEach((el, i) => el.style.setProperty("--i", i)));

        // ---- Count-up numbers ("150+" counts 0 -> 150, keeps the "+") ----
        const counter = new IntersectionObserver(entries => entries.forEach(e => {
            if (!e.isIntersecting) return;
            counter.unobserve(e.target);
            const el = e.target, m = el.textContent.trim().match(/^(\d+(?:\.\d+)?)(.*)$/);
            if (!m || !motion) return;
            const end = parseFloat(m[1]), decimals = (m[1].split(".")[1] || "").length, start = performance.now();
            const step = now => {
                const p = Math.min(1, (now - start) / 1400), eased = 1 - Math.pow(1 - p, 3);
                el.textContent = (end * eased).toFixed(decimals) + m[2];
                if (p < 1) requestAnimationFrame(step);
            };
            requestAnimationFrame(step);
        }), { threshold: 0.6 });
        document.querySelectorAll("[data-count]").forEach(el => counter.observe(el));

        // ---- Mouse-only effects (skipped on phones and when motion is off) ----
        const finePointer = window.matchMedia("(pointer: fine)").matches;
        if (finePointer) {
            // Spotlight that follows the mouse inside cards
            document.querySelectorAll("[data-spotlight]").forEach(el => el.addEventListener("pointermove", e => {
                const r = el.getBoundingClientRect();
                el.style.setProperty("--mx", (e.clientX - r.left) + "px");
                el.style.setProperty("--my", (e.clientY - r.top) + "px");
            }));
            // Gentle 3D tilt toward the mouse
            document.querySelectorAll("[data-tilt]").forEach(el => {
                el.addEventListener("pointermove", e => {
                    if (!motion) return;
                    const r = el.getBoundingClientRect();
                    const x = (e.clientX - r.left) / r.width - .5, y = (e.clientY - r.top) / r.height - .5;
                    el.style.setProperty("--ry", (x * 8).toFixed(2) + "deg");
                    el.style.setProperty("--rx", (-y * 8).toFixed(2) + "deg");
                });
                el.addEventListener("pointerleave", () => { el.style.setProperty("--rx", "0deg"); el.style.setProperty("--ry", "0deg"); });
            });
            // Magnetic buttons lean toward the mouse
            document.querySelectorAll("[data-magnetic]").forEach(el => {
                el.addEventListener("pointermove", e => {
                    if (!motion) return;
                    const r = el.getBoundingClientRect();
                    const dx = e.clientX - (r.left + r.width / 2), dy = e.clientY - (r.top + r.height / 2);
                    el.style.transform = `translate(${dx * .25}px, ${dy * .35}px)`;
                });
                el.addEventListener("pointerleave", () => { el.style.transform = ""; });
            });
            // Cursor ring that trails the mouse and grows over links
            const ring = document.createElement("div");
            ring.className = "cursor"; ring.setAttribute("aria-hidden", "true");
            document.body.appendChild(ring);
            let mx = 0, my = 0, rx = 0, ry = 0;
            addEventListener("pointermove", e => { mx = e.clientX; my = e.clientY; ring.classList.toggle("show", motion); }, { passive: true });
            document.addEventListener("pointerleave", () => ring.classList.remove("show"));
            document.querySelectorAll("a, button").forEach(el => {
                el.addEventListener("pointerenter", () => ring.classList.add("hover"));
                el.addEventListener("pointerleave", () => ring.classList.remove("hover"));
            });
            const follow = () => {
                rx += (mx - rx) * .18; ry += (my - ry) * .18;
                ring.style.transform = `translate(${rx}px, ${ry}px)`;
                requestAnimationFrame(follow);
            };
            follow();
        }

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
