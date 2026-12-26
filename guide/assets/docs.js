/* ==========================================================================
   E-Bank Docs — génère le header, la navigation, la table des matières,
   la recherche, les blocs de code et les onglets. Chaque page HTML ne contient
   que son contenu dans <main class="doc">.
   ========================================================================== */
(function () {
  'use strict';

  // ---------------------------------------------------------------------
  // Plan du guide (ordre = ordre de lecture "pas à pas")
  // ---------------------------------------------------------------------
  const NAV = [
    {
      title: 'Démarrer',
      items: [
        { href: 'index.html', label: 'Introduction', icon: 'bi-house', keys: 'accueil présentation fonctionnalités' },
        { href: 'quick-start.html', label: 'Démarrage rapide', icon: 'bi-lightning-charge', keys: 'docker compose lancer installer run' },
        { href: 'architecture.html', label: 'Architecture', icon: 'bi-diagram-3', keys: 'schéma flux micro-services eureka gateway mcp' },
        { href: 'stack.html', label: 'Technologies & dépendances', icon: 'bi-box-seam', keys: 'pom maven versions spring boot cloud ai angular npm' },
      ],
    },
    {
      title: 'Back-end · pas à pas',
      items: [
        { href: '01-discovery.html', label: 'Discovery Service (Eureka)', num: 1, keys: 'eureka server registry enregistrement' },
        { href: '02-customer-service.html', label: 'Customer Service', num: 2, keys: 'client entity jpa h2 repository mcp tool rest' },
        { href: '03-ebank-service.html', label: 'Ebank Service', num: 3, keys: 'compte bancaire openfeign resilience4j circuit breaker' },
        { href: '04-gateway.html', label: 'Gateway Service', num: 4, keys: 'spring cloud gateway routes cors discovery locator' },
        { href: '05-ebank-bot.html', label: 'Agent IA, Telegram & Discord', num: 5, keys: 'spring ai chatclient mcp client ollama telegram discord mémoire' },
      ],
    },
    {
      title: 'Front-end · pas à pas',
      items: [
        { href: '06-angular-setup.html', label: 'Projet Angular & design system', num: 6, keys: 'ng new routes config theme css layout sidebar' },
        { href: '07-angular-features.html', label: 'Services, pages & chatbot', num: 7, keys: 'httpclient signals rxjs comptes clients chat markdown pipe' },
      ],
    },
    {
      title: 'Déploiement',
      items: [{ href: '08-docker.html', label: 'Docker & Docker Compose', num: 8, keys: 'dockerfile nginx compose healthcheck env postgres ip eureka' }],
    },
    {
      title: 'Évolutions · pas à pas',
      items: [
        { href: '09-postgresql.html', label: 'Migrer vers PostgreSQL', num: 9, keys: 'base de données sql postgres h2 datasource volume pgadmin persistance' },
        { href: '10-operations.html', label: 'Opérations : crédit, débit, virement', num: 10, keys: 'transaction operation credit debit transfert virement solde exception validation' },
        { href: '11-security-backend.html', label: 'Authentification JWT (back-end)', num: 11, keys: 'jwt token rôles admin client spring security resource server feign (remplacé par keycloak)' },
        { href: '12-security-frontend.html', label: 'Connexion, rôles & écrans (front)', num: 12, keys: 'login logout interceptor guard espace client tableau de bord formulaire nouveau client lazy loading' },
      ],
    },
    {
      title: 'Suite : crédit, Kafka & Keycloak',
      items: [
        { href: '13-keycloak.html', label: 'Keycloak : OIDC & OAuth2', num: 13, keys: 'keycloak oidc oauth2 pkce realm royaume jwks resource server conseiller client bot client credentials admin api keycloak-js' },
        { href: '14-credit-service.html', label: 'Credit Service', num: 14, keys: 'demande de crédit référence statut en attente décision motif conseiller stats délai' },
        { href: '15-kafka.html', label: 'Kafka, outbox & notifications', num: 15, keys: 'kafka kraft topic partition clé offset outbox idempotence notification-service consumer doublon rejeu' },
        { href: '16-telegram-mcp.html', label: 'Dépôt via Telegram & MCP', num: 16, keys: 'telegram bot mcp outil tool submitCreditRequest liaison code confirmation récapitulatif chatId agent' },
        { href: '17-angular-credits.html', label: 'Écrans crédit (Angular)', num: 17, keys: 'mes crédits notifications tableau de bord conseiller période filtre vue kafka badge' },
        { href: '18-extensions.html', label: 'Extensions & observabilité', num: 18, keys: 'audit journal reporting-service projection cqrs zipkin tracing trace panne incident traceId suivi statut' },
      ],
    },
    {
      title: 'Référence',
      items: [
        { href: 'demo.html', label: 'Scénarios de démonstration', icon: 'bi-play-circle', keys: 'démo scénario test consigne rejeu cloisonnement interrompu' },
        { href: 'api-reference.html', label: 'Référence API & outils MCP', icon: 'bi-braces', keys: 'endpoints rest get post json mcp tools' },
        { href: 'troubleshooting.html', label: 'Dépannage', icon: 'bi-life-preserver', keys: 'erreurs bugs 404 cors placeholder telegram eureka git push' },
      ],
    },
  ];

  const FLAT = NAV.flatMap((g) => g.items.map((i) => ({ ...i, group: g.title })));
  const current = location.pathname.split('/').pop() || 'index.html';
  const main = document.querySelector('main.doc');
  if (!main) return;

  // ---------------------------------------------------------------------
  // Header
  // ---------------------------------------------------------------------
  const header = document.createElement('header');
  header.className = 'site-header';
  header.innerHTML = `
    <button class="menu-btn" aria-label="Menu"><i class="bi bi-list"></i></button>
    <a class="brand" href="index.html">
      <span class="brand-logo"><i class="bi bi-bank2"></i></span>
      E-Bank <span class="brand-tag">Guide</span>
    </a>
    <div class="search">
      <i class="bi bi-search"></i>
      <input type="search" placeholder="Rechercher dans le guide…" aria-label="Rechercher" />
      <kbd>Ctrl K</kbd>
      <div class="search-results" role="listbox"></div>
    </div>
    <a class="header-link" href="../README.md"><i class="bi bi-file-earmark-text"></i><span>README</span></a>`;

  // ---------------------------------------------------------------------
  // Sidebar
  // ---------------------------------------------------------------------
  const sidebar = document.createElement('nav');
  sidebar.className = 'sidebar';
  sidebar.setAttribute('aria-label', 'Sommaire du guide');
  sidebar.innerHTML = NAV.map(
    (g) => `
    <div class="nav-group">
      <span class="nav-title">${g.title}</span>
      ${g.items
        .map(
          (i) => `<a class="nav-link${i.href === current ? ' active' : ''}" href="${i.href}">
            ${i.num ? `<span class="num">${i.num}</span>` : `<i class="bi ${i.icon}"></i>`}
            <span>${i.label}</span></a>`,
        )
        .join('')}
    </div>`,
  ).join('');

  // ---------------------------------------------------------------------
  // Layout : header + [sidebar | contenu | toc]
  // ---------------------------------------------------------------------
  const layout = document.createElement('div');
  layout.className = 'layout';
  const toc = document.createElement('aside');
  toc.className = 'toc';
  main.parentNode.insertBefore(header, main);
  main.parentNode.insertBefore(layout, main);
  layout.append(sidebar, main, toc);

  // Fil d'Ariane
  const me = FLAT.find((i) => i.href === current);
  if (me && !main.querySelector('.hero')) {
    const bc = document.createElement('div');
    bc.className = 'breadcrumb';
    bc.innerHTML = `${me.group} <i class="bi bi-chevron-right"></i> ${me.num ? 'Étape ' + me.num : me.label}`;
    main.prepend(bc);
  }

  // ---------------------------------------------------------------------
  // Blocs de code : <script type="text/x-code" data-lang="java" data-file="...">
  // (le contenu n'a pas besoin d'être échappé)
  // ---------------------------------------------------------------------
  const LANG_LABEL = { xml: 'XML', html: 'HTML', ini: 'properties', ts: 'TypeScript', typescript: 'TypeScript', bash: 'Terminal', shell: 'Terminal' };
  main.querySelectorAll('script[type="text/x-code"]').forEach((s) => {
    const lang = s.dataset.lang || 'plaintext';
    const code = dedent(s.textContent);
    const block = document.createElement('div');
    block.className = 'code';
    block.innerHTML = `
      <div class="code-head">
        <span class="code-file">${s.dataset.file ? '<i class="bi bi-file-earmark-code"></i> ' + escapeHtml(s.dataset.file) : ''}</span>
        <span class="code-lang">${LANG_LABEL[lang] || lang}</span>
        <button class="code-copy" type="button"><i class="bi bi-copy"></i> Copier</button>
      </div>
      <pre><code class="language-${lang === 'html' ? 'xml' : lang}"></code></pre>`;
    const el = block.querySelector('code');
    el.textContent = code;
    if (window.hljs) {
      try {
        window.hljs.highlightElement(el);
      } catch (e) {
        /* langue non chargée : le code reste lisible sans couleurs */
      }
    }
    block.querySelector('.code-copy').addEventListener('click', (ev) => {
      const btn = ev.currentTarget;
      copyText(code).then(() => {
        btn.innerHTML = '<i class="bi bi-check2"></i> Copié';
        setTimeout(() => (btn.innerHTML = '<i class="bi bi-copy"></i> Copier'), 1500);
      });
    });
    s.replaceWith(block);
  });

  // ---------------------------------------------------------------------
  // Onglets : <div class="tabs"><div class="tab" data-label="...">…</div></div>
  // ---------------------------------------------------------------------
  main.querySelectorAll('.tabs').forEach((tabs) => {
    const panes = [...tabs.querySelectorAll(':scope > .tab')];
    const bar = document.createElement('div');
    bar.className = 'tab-buttons';
    panes.forEach((pane, i) => {
      const b = document.createElement('button');
      b.type = 'button';
      b.textContent = pane.dataset.label;
      b.addEventListener('click', () => {
        panes.forEach((p, j) => (p.hidden = j !== i));
        bar.querySelectorAll('button').forEach((x, j) => x.classList.toggle('active', j === i));
      });
      bar.appendChild(b);
      pane.hidden = i !== 0;
    });
    bar.firstChild.classList.add('active');
    tabs.prepend(bar);
  });

  // Tableaux : enveloppe pour le défilement horizontal sur mobile
  main.querySelectorAll('table').forEach((t) => {
    if (t.parentElement.classList.contains('table-wrap')) return;
    const w = document.createElement('div');
    w.className = 'table-wrap';
    t.replaceWith(w);
    w.appendChild(t);
  });

  // ---------------------------------------------------------------------
  // Ancres + table des matières
  // ---------------------------------------------------------------------
  const heads = [...main.querySelectorAll('h2, h3')];
  const used = new Set();
  heads.forEach((h) => {
    h.dataset.label = h.textContent.trim();   // texte complet, avant l'ajout du "#"
    if (!h.id) {
      let id = slugify(h.textContent);
      while (used.has(id)) id += '-2';
      h.id = id;
    }
    used.add(h.id);
    const a = document.createElement('a');
    a.className = 'anchor';
    a.href = '#' + h.id;
    a.textContent = '#';
    a.setAttribute('aria-hidden', 'true');
    h.appendChild(a);
  });
  if (heads.length) {
    toc.innerHTML =
      '<p class="toc-title">Sur cette page</p>' +
      heads
        .map((h) => `<a class="lvl-${h.tagName[1]}" href="#${h.id}">${escapeHtml(h.dataset.label)}</a>`)
        .join('');
    const links = new Map([...toc.querySelectorAll('a')].map((a) => [a.getAttribute('href').slice(1), a]));
    const visible = new Set();
    const io = new IntersectionObserver(
      (entries) => {
        entries.forEach((e) => (e.isIntersecting ? visible.add(e.target.id) : visible.delete(e.target.id)));
        const first = heads.find((h) => visible.has(h.id));
        if (first) {
          links.forEach((a) => a.classList.remove('active'));
          links.get(first.id)?.classList.add('active');
        }
      },
      { rootMargin: '-70px 0px -65% 0px' },
    );
    heads.forEach((h) => io.observe(h));
  }

  // ---------------------------------------------------------------------
  // Page précédente / suivante + pied de page
  // ---------------------------------------------------------------------
  const idx = FLAT.findIndex((i) => i.href === current);
  if (idx >= 0) {
    const prev = FLAT[idx - 1];
    const next = FLAT[idx + 1];
    const pager = document.createElement('nav');
    pager.className = 'pager';
    pager.innerHTML =
      (prev ? `<a class="prev" href="${prev.href}"><small><i class="bi bi-arrow-left"></i> Précédent</small><strong>${prev.label}</strong></a>` : '') +
      (next ? `<a class="next" href="${next.href}"><small>Suivant <i class="bi bi-arrow-right"></i></small><strong>${next.label}</strong></a>` : '');
    main.appendChild(pager);
  }
  const footer = document.createElement('p');
  footer.className = 'site-footer';
  footer.textContent = 'E-Bank · Architecture micro-services avec Spring Cloud, Spring AI, MCP et Angular — Boussaid Mohamed Amine';
  main.appendChild(footer);

  // ---------------------------------------------------------------------
  // Recherche (titres, mots-clés et intertitres de la page courante)
  // ---------------------------------------------------------------------
  const input = header.querySelector('.search input');
  const results = header.querySelector('.search-results');
  const localHeads = heads.map((h) => ({ href: '#' + h.id, label: h.dataset.label, group: 'Sur cette page', keys: '' }));
  let active = 0;

  function render(q) {
    const norm = normalize(q);
    if (!norm) {
      results.classList.remove('open');
      return;
    }
    const hits = [...FLAT, ...localHeads]
      .filter((i) => normalize(`${i.label} ${i.keys} ${i.group}`).includes(norm))
      .slice(0, 12);
    active = 0;
    results.innerHTML = hits.length
      ? hits.map((h, i) => `<a href="${h.href}" class="${i === 0 ? 'active' : ''}">${escapeHtml(h.label)}<small>${h.group}</small></a>`).join('')
      : '<div class="search-empty">Aucun résultat</div>';
    results.classList.add('open');
  }

  input.addEventListener('input', () => render(input.value));
  input.addEventListener('keydown', (e) => {
    const items = [...results.querySelectorAll('a')];
    if (!items.length) return;
    if (e.key === 'ArrowDown' || e.key === 'ArrowUp') {
      e.preventDefault();
      active = (active + (e.key === 'ArrowDown' ? 1 : -1) + items.length) % items.length;
      items.forEach((a, i) => a.classList.toggle('active', i === active));
    } else if (e.key === 'Enter') {
      e.preventDefault();
      location.href = items[active].getAttribute('href');
      results.classList.remove('open');
    } else if (e.key === 'Escape') {
      results.classList.remove('open');
      input.blur();
    }
  });
  document.addEventListener('click', (e) => {
    if (!header.querySelector('.search').contains(e.target)) results.classList.remove('open');
  });
  document.addEventListener('keydown', (e) => {
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
      e.preventDefault();
      input.focus();
      input.select();
    }
  });

  // Menu mobile
  header.querySelector('.menu-btn').addEventListener('click', () => document.body.classList.toggle('nav-open'));
  sidebar.addEventListener('click', (e) => {
    if (e.target.closest('a')) document.body.classList.remove('nav-open');
  });

  // Fait défiler la sidebar jusqu'à la page active (sans bouger la page)
  const activeLink = sidebar.querySelector('.nav-link.active');
  if (activeLink) sidebar.scrollTop = activeLink.offsetTop - sidebar.clientHeight / 2;

  // Les ids générés par ce script n'existaient pas au chargement : on rejoue l'ancre de l'URL
  if (location.hash) {
    const target = document.getElementById(decodeURIComponent(location.hash.slice(1)));
    if (target) target.scrollIntoView();
  }

  // ---------------------------------------------------------------------
  // Utilitaires
  // ---------------------------------------------------------------------
  function dedent(text) {
    const lines = text.replace(/^\n+|\s+$/g, '').split('\n');
    const indent = Math.min(...lines.filter((l) => l.trim()).map((l) => l.match(/^\s*/)[0].length));
    return lines.map((l) => l.slice(indent)).join('\n');
  }

  function escapeHtml(s) {
    return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }

  function normalize(s) {
    return s.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '').trim();
  }

  function slugify(s) {
    return normalize(s).replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'section';
  }

  function copyText(text) {
    if (navigator.clipboard && window.isSecureContext) return navigator.clipboard.writeText(text);
    // Repli pour file:// (pas de contexte sécurisé)
    const ta = document.createElement('textarea');
    ta.value = text;
    ta.style.position = 'fixed';
    ta.style.opacity = '0';
    document.body.appendChild(ta);
    ta.select();
    document.execCommand('copy');
    ta.remove();
    return Promise.resolve();
  }
})();
