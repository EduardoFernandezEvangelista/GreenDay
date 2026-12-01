/*
 * Comportamentos globais da aplicação:
 * carregamento inicial, tema, barra lateral e transição entre páginas.
 */

(() => {
    const CSS_VERSION = 'v3';
    const savedCssVersion = localStorage.getItem('greenday_css_version');

    if (savedCssVersion !== CSS_VERSION) {
        document.querySelectorAll('link[rel="stylesheet"]').forEach((link) => {
            const href = link.getAttribute('href');
            if (href && !href.includes('?v=')) {
                link.setAttribute('href', href + (href.includes('?') ? '&' : '?') + 'v=' + CSS_VERSION);
            }
        });
        localStorage.setItem('greenday_css_version', CSS_VERSION);
        setTimeout(() => location.reload(), 100);
        return;
    }

    const loader = document.getElementById('page-loader');

    window.addEventListener('load', () => {
        setTimeout(() => loader?.classList.add('hide'), 450);
    });

    const PALETTES = ['claro', 'esmeralda', 'oceano', 'terra', 'noite', 'neve'];
    const LEGACY_PALETTES = { oceano: 'oceano', terra: 'terra', noite: 'noite', neve: 'neve' };
    const savedRaw = localStorage.getItem('greenday_palette') || 'claro';
    const savedPalette = PALETTES.includes(LEGACY_PALETTES[savedRaw] || savedRaw) ? (LEGACY_PALETTES[savedRaw] || savedRaw) : 'claro';

    function syncPaletteButtons(nome) {
        document.querySelectorAll('[data-palette]').forEach((btn) => {
            const active = btn.dataset.palette === nome;
            btn.setAttribute('aria-pressed', active ? 'true' : 'false');
            btn.classList.toggle('is-active', active);
        });
    }

    function aplicarPalette(nome, options = {}) {
        const palette = PALETTES.includes(nome) ? nome : 'claro';
        document.documentElement.classList.remove(...PALETTES.map(p => `palette-${p}`));
        document.documentElement.classList.add(`palette-${palette}`);
        localStorage.setItem('greenday_palette', palette);
        syncPaletteButtons(palette);
        if (options.closePanels) {
            document.querySelectorAll('.palette-picker.open').forEach((picker) => {
                picker.classList.remove('open');
                picker.querySelector('.palette-toggle')?.setAttribute('aria-expanded', 'false');
            });
        }
    }

    aplicarPalette(savedPalette);

    document.querySelectorAll('.palette-picker').forEach((picker) => {
        const toggle = picker.querySelector('.palette-toggle');
        const panel = picker.querySelector('.palette-panel');
        if (!toggle || !panel) return;

        const closePicker = () => {
            picker.classList.remove('open');
            toggle.setAttribute('aria-expanded', 'false');
        };
        const openPicker = () => {
            document.querySelectorAll('.palette-picker.open').forEach((other) => {
                if (other !== picker) {
                    other.classList.remove('open');
                    other.querySelector('.palette-toggle')?.setAttribute('aria-expanded', 'false');
                }
            });
            picker.classList.add('open');
            toggle.setAttribute('aria-expanded', 'true');
        };

        toggle.addEventListener('click', (event) => {
            event.stopPropagation();
            picker.classList.contains('open') ? closePicker() : openPicker();
        });

        picker.addEventListener('mouseenter', () => {
            if (window.matchMedia('(hover: hover)').matches) openPicker();
        });
        picker.addEventListener('mouseleave', () => {
            if (window.matchMedia('(hover: hover)').matches) closePicker();
        });
        picker.addEventListener('focusin', openPicker);
        picker.addEventListener('focusout', (event) => {
            if (!picker.contains(event.relatedTarget)) closePicker();
        });

        panel.addEventListener('click', (event) => event.stopPropagation());
    });

    document.querySelectorAll('[data-palette]').forEach((btn) => {
        btn.addEventListener('click', () => aplicarPalette(btn.dataset.palette, { closePanels: true }));
    });

    document.addEventListener('click', () => {
        document.querySelectorAll('.palette-picker.open').forEach((picker) => {
            picker.classList.remove('open');
            picker.querySelector('.palette-toggle')?.setAttribute('aria-expanded', 'false');
        });
    });

    document.addEventListener('keydown', (event) => {
        if (event.key === 'Escape') {
            document.querySelectorAll('.palette-picker.open').forEach((picker) => {
                picker.classList.remove('open');
                picker.querySelector('.palette-toggle')?.setAttribute('aria-expanded', 'false');
            });
        }
    });

    const sidebar = document.querySelector('.navbar');
    if (sidebar) {
        document.body.classList.add('has-sidebar');
    }

    if (localStorage.getItem('greenday_sidebar') === 'collapsed') {
        sidebar?.classList.add('collapsed');
    }

    document.getElementById('sidebar-toggle')?.addEventListener('click', () => {
        sidebar?.classList.toggle('collapsed');
        localStorage.setItem(
            'greenday_sidebar',
            sidebar?.classList.contains('collapsed') ? 'collapsed' : 'expanded'
        );
    });

    const paginaAtual = location.pathname.replace('/', '').split('/')[0] || 'dashboard';
    document.querySelector(`[data-nav="${paginaAtual}"]`)?.classList.add('active');

    // Aplica uma transição leve antes da navegação interna, sem interferir em
    // Ctrl/Cmd + clique nem no endpoint de logout.
    document.querySelectorAll('a[href]').forEach((link) => {
        const href = link.getAttribute('href');

        if (href && href.startsWith('/') && !href.startsWith('//')) {
            link.addEventListener('click', (event) => {
                if (event.ctrlKey || event.metaKey || href === '/logout') {
                    return;
                }

                document.body.classList.add('page-leaving');
            });
        }
    });
})();
