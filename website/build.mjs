// Builds the DigiDuka website into dist/: plain HTML, one stylesheet and images. No JavaScript reaches the browser.
//
//   node build.mjs           build; any unfilled [PLACEHOLDER] in site.json is highlighted on the pages
//   node build.mjs --check   also refuse (exit 1) while any placeholder is unfilled: run before going live
//
// Either way the build refuses when the two languages differ in shape.
//
// No dependencies: Node 20 or later is enough.

import { createHash } from 'node:crypto'
import { cpSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import en from './content/en.js'
import sw from './content/sw.js'

const ROOT = dirname(fileURLToPath(import.meta.url))
const OUT = join(ROOT, 'dist')
const CHECK = process.argv.includes('--check')
const site = JSON.parse(readFileSync(join(ROOT, 'site.json'), 'utf8'))
const LANGS = [en, sw]

// The photos are not ours: each is used under its licence, which asks for this credit on every page that shows it.
// The pictures of the app are real screens from Duka Close, taken with a demo shop.
const PHOTOS = [
    { author: 'Isaiah Maghanga', page: 'https://commons.wikimedia.org/wiki/File:Shop_Keeper.jpg', license: 'CC BY-SA 4.0', licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0/' },
    { author: 'Robertmbau', page: 'https://commons.wikimedia.org/wiki/File:IMG_20171008_131054_9CS.jpg', license: 'CC BY-SA 4.0', licenseUrl: 'https://creativecommons.org/licenses/by-sa/4.0/' },
    { author: 'Fiona Graham', page: 'https://commons.wikimedia.org/wiki/File:M-PESA_mobile_money_and_Equity_agent,_Nairobi,_Kenya.jpg', license: 'CC BY-SA 2.0', licenseUrl: 'https://creativecommons.org/licenses/by-sa/2.0/' },
]

// ------------------------------------------------------------------ checks

function shape(value) {
    if (Array.isArray(value)) return value.map(shape)
    if (value && typeof value === 'object') {
        return Object.fromEntries(Object.keys(value).sort().map((k) => [k, k === 'paths' || k === 'lang' || k === 'name' ? '' : shape(value[k])]))
    }
    return typeof value
}

// A page missing in one language is never acceptable, so this one stops every build
if (JSON.stringify(shape(en)) !== JSON.stringify(shape(sw))) {
    console.error('content/en.js and content/sw.js do not have the same sections, keys and list lengths.')
    process.exit(1)
}

const problems = []
const unfilled = Object.entries(site).filter(([, v]) => typeof v === 'string' && /^\[.*\]$/.test(v)).map(([k]) => k)
if (unfilled.length) {
    problems.push(`site.json still has placeholders: ${unfilled.join(', ')}.`)
}
if (problems.length) {
    for (const p of problems) console[CHECK ? 'error' : 'warn'](`${CHECK ? 'Not ready' : 'Warning'}: ${p}`)
    if (CHECK) process.exit(1)
}

// ------------------------------------------------------------------ text helpers

const escape = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;')

/** A site.json value, escaped, with an unfilled placeholder made impossible to miss. */
function value(key) {
    const v = site[key]
    if (v === undefined) throw new Error(`Unknown placeholder {${key}}`)
    if (typeof v === 'string' && /^\[.*\]$/.test(v)) return `<mark class="todo">${escape(v)}</mark>`
    if (key === 'email') return `<a href="mailto:${escape(v)}">${escape(v)}</a>`
    if (key === 'siteUrl' || key === 'appUrl') return `<a href="${escape(v)}">${escape(v.replace('https://', ''))}</a>`
    return escape(v)
}

/** Content strings are our own HTML; only the {placeholders} come from site.json. */
const fill = (text) => text.replace(/\{(\w+)\}/g, (_, key) => value(key))
/** For attributes and the <title>: no markup at all. */
const plain = (text) => text.replace(/\{(\w+)\}/g, (_, key) => site[key]).replace(/<[^>]+>/g, '')

const whatsapp = (text) => `https://wa.me/${site.whatsapp}?text=${encodeURIComponent(text)}`
const tel = `tel:${site.phone}`
/** The signup page in the app; a plan code there picks that plan for them. */
const signup = (plan) => `${site.appUrl}/signup${plan ? `?plan=${plan}` : ''}`
/** The guide pages, in the order they are listed. Each needs an entry in guides.items and in paths, in both languages. */
const GUIDES = ['pos', 'deni', 'stock', 'cash']
/** The app's plan codes, in the order of pricing.plans in the content files. */
const PLAN_CODES = ['STARTER', 'GROWTH', 'BUSINESS']

const MONTHS = {
    en: ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'],
    sw: ['Januari', 'Februari', 'Machi', 'Aprili', 'Mei', 'Juni', 'Julai', 'Agosti', 'Septemba', 'Oktoba', 'Novemba', 'Desemba'],
}
function longDate(iso, lang) {
    const [y, m, d] = iso.split('-').map(Number)
    return `${d} ${MONTHS[lang][m - 1]} ${y}`
}

// ------------------------------------------------------------------ icons and pictures

const ICON_PATHS = {
    check: '<path d="M5 12.5l4.2 4.2L19 7"/>',
    arrow: '<path d="M5 12h14M13 6l6 6-6 6"/>',
    phone: '<path d="M5 4h3.5l1.5 4.5-2.2 1.3a11 11 0 0 0 6.4 6.4l1.3-2.2L20 15.5V19a1.5 1.5 0 0 1-1.6 1.5C10.6 20 4 13.4 3.5 5.6A1.5 1.5 0 0 1 5 4z"/>',
    mail: '<rect x="3" y="5" width="18" height="14" rx="2.5"/><path d="M3.5 6.5L12 13l8.5-6.5"/>',
    pin: '<path d="M12 21s7-6.2 7-11.5a7 7 0 1 0-14 0C5 14.8 12 21 12 21z"/><circle cx="12" cy="9.5" r="2.5"/>',
    alert: '<circle cx="12" cy="12" r="9"/><path d="M12 7.5v5.5M12 16.5v.01"/>',
    coins: '<ellipse cx="12" cy="6.5" rx="7" ry="3"/><path d="M5 6.5v5c0 1.7 3.1 3 7 3s7-1.3 7-3v-5M5 11.5v5c0 1.7 3.1 3 7 3s7-1.3 7-3v-5"/>',
    box: '<path d="M12 3l8 4.5v9L12 21l-8-4.5v-9z"/><path d="M4 7.5l8 4.5 8-4.5M12 12v9"/>',
    shield: '<path d="M12 3l7 3v5.5c0 4.5-3 8-7 9.5-4-1.5-7-5-7-9.5V6z"/><path d="M9 12l2 2 4-4"/>',
    mobile: '<rect x="7" y="2.5" width="10" height="19" rx="2.5"/><path d="M11 18h2"/>',
    sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2.5v2M12 19.5v2M4.6 4.6L6 6M18 18l1.4 1.4M2.5 12h2M19.5 12h2M4.6 19.4L6 18M18 6l1.4-1.4"/>',
    store: '<path d="M4 10v10h16V10"/><path d="M3 9.5L5 4h14l2 5.5a2.5 2.5 0 0 1-5 0 2.5 2.5 0 0 1-2.5 2.5h-3A2.5 2.5 0 0 1 8 9.5a2.5 2.5 0 0 1-5 0z"/><path d="M10 20v-5h4v5"/>',
    moon: '<path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z"/>',
    trend: '<path d="M3 17l6-6 4 4 8-8"/><path d="M15 7h6v6"/>',
    users: '<circle cx="9" cy="8" r="3.5"/><path d="M3 20c0-3.3 2.7-6 6-6s6 2.7 6 6"/><path d="M16 4.5a3.5 3.5 0 0 1 0 7M18 14c2 .8 3 2.8 3 6"/>',
}
const icon = (name, cls = 'icon') => `<svg class="${cls}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ICON_PATHS[name]}</svg>`

/** WhatsApp's own mark: a filled shape, unlike the line icons above. */
const whatsappIcon = (cls = 'icon') => `<svg class="${cls} icon-whatsapp" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M17.472 14.382c-.297-.149-1.758-.867-2.03-.967-.273-.099-.471-.148-.67.15-.197.297-.767.966-.94 1.164-.173.199-.347.223-.644.075-.297-.15-1.255-.463-2.39-1.475-.883-.788-1.48-1.761-1.653-2.059-.173-.297-.018-.458.13-.606.134-.133.298-.347.446-.52.149-.174.198-.298.298-.497.099-.198.05-.371-.025-.52-.075-.149-.669-1.612-.916-2.207-.242-.579-.487-.5-.669-.51-.173-.008-.371-.01-.57-.01-.198 0-.52.074-.792.372-.272.297-1.04 1.016-1.04 2.479 0 1.462 1.065 2.875 1.213 3.074.149.198 2.096 3.2 5.077 4.487.709.306 1.262.489 1.694.625.712.227 1.36.195 1.871.118.571-.085 1.758-.719 2.006-1.413.248-.694.248-1.289.173-1.413-.074-.124-.272-.198-.57-.347m-5.421 7.403h-.004a9.87 9.87 0 01-5.031-1.378l-.361-.214-3.741.982.998-3.648-.235-.374a9.86 9.86 0 01-1.51-5.26c.001-5.45 4.436-9.884 9.888-9.884 2.64 0 5.122 1.03 6.988 2.898a9.825 9.825 0 012.893 6.994c-.003 5.45-4.437 9.884-9.885 9.884m8.413-18.297A11.815 11.815 0 0012.05 0C5.495 0 .16 5.335.157 11.892c0 2.096.547 4.142 1.588 5.945L.057 24l6.305-1.654a11.882 11.882 0 005.683 1.448h.005c6.554 0 11.89-5.335 11.893-11.893a11.821 11.821 0 00-3.48-8.413Z"/></svg>`

/** An image from static/img. widths: the sizes the image script made, smallest first. */
function picture(name, { alt, width, height, widths, sizes = '100vw', cls = '', eager = false }) {
    const src = widths ? `/img/${name}-${widths.at(-1)}.webp` : `/img/${name}.webp`
    const srcset = widths ? ` srcset="${widths.map((w) => `/img/${name}-${w}.webp ${w}w`).join(', ')}" sizes="${sizes}"` : ''
    const loading = eager ? ' fetchpriority="high"' : ' loading="lazy"'
    return `<img${cls ? ` class="${cls}"` : ''} src="${src}"${srcset} width="${width}" height="${height}" alt="${escape(alt)}"${loading} decoding="async">`
}
/** Facts for search engines. A data block, not a script: the browser never runs it, so the no-script rule still holds. */
const jsonLd = (graph) => `<script type="application/ld+json">${JSON.stringify({ '@context': 'https://schema.org', '@graph': graph }).replace(/</g, '\\u003c')}</script>`
const ORG_ID = `${site.siteUrl}/#organization`

const phone = (name, alt, extra = '', eager = false) =>
    `<div class="phone ${extra}">${picture(name, { alt, width: 780, height: 1688, eager })}</div>`
const browser = (name, alt) => `<div class="browser"><div class="browser-bar" aria-hidden="true"><span></span><span></span><span></span><em>${escape(site.appUrl.replace('https://', ''))}</em></div>${picture(name, { alt, width: 1400, height: 891 })}</div>`

// ------------------------------------------------------------------ the stylesheet, named by its content

rmSync(OUT, { recursive: true, force: true })
cpSync(join(ROOT, 'static'), OUT, { recursive: true })
const css = readFileSync(join(ROOT, 'style.css'), 'utf8')
const cssName = `style.${createHash('sha256').update(css).digest('hex').slice(0, 10)}.css`
writeFileSync(join(OUT, cssName), css)

// ------------------------------------------------------------------ the frame every page shares

const LOGO = `<svg class="logo" viewBox="0 0 36 36" aria-hidden="true"><rect width="36" height="36" rx="10" fill="#0f5a47"/><path d="M11 9.5v17" stroke="#c9972f" stroke-width="2" stroke-linecap="round" fill="none"/><path d="M16 13.5h10M16 18h10M16 22.5h6.5" stroke="#fff" stroke-width="2" stroke-linecap="round" fill="none"/></svg>`

function page({ t, key, title, description, body, home = false, type = 'website', facts = null, noindex = false }) {
    const other = t === en ? sw : en
    const url = site.siteUrl + t.paths[key]
    const sectionLink = (id, label) => `<a href="${home ? '' : t.paths.home}#${id}">${escape(label)}</a>`
    const credits = PHOTOS.map((p) => `<a href="${p.page}">${escape(p.author)}</a> (<a href="${p.licenseUrl}">${p.license}</a>)`).join(', ')
    return `<!doctype html>
<html lang="${t.lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${escape(title)}</title>
<meta name="description" content="${escape(description)}">
${noindex ? '<meta name="robots" content="noindex">' : `<link rel="canonical" href="${url}">
${LANGS.map((l) => `<link rel="alternate" hreflang="${l.lang}" href="${site.siteUrl + l.paths[key]}">`).join('\n')}
<link rel="alternate" hreflang="x-default" href="${site.siteUrl + en.paths[key]}">`}
<meta property="og:type" content="${type}">
<meta property="og:locale" content="${t.lang}_KE">
<meta property="og:locale:alternate" content="${other.lang}_KE">
<meta property="og:site_name" content="${escape(site.brand)}">
<meta property="og:title" content="${escape(title)}">
<meta property="og:description" content="${escape(description)}">
<meta property="og:url" content="${url}">
<meta property="og:image" content="${site.siteUrl}/img/og.jpg">
<meta property="og:image:width" content="1200">
<meta property="og:image:height" content="630">
<meta property="og:image:alt" content="${escape(t.hero.eyebrow)}">
<meta name="twitter:card" content="summary_large_image">
<meta name="theme-color" content="#0a3b2f">
<link rel="icon" href="/favicon.ico" sizes="48x48">
<link rel="icon" href="/icons/icon.svg" type="image/svg+xml">
<link rel="apple-touch-icon" href="/icons/icon-192.png">
<link rel="preload" href="/fonts/public-sans-latin-wght-normal.woff2" as="font" type="font/woff2" crossorigin>
<link rel="preload" href="/fonts/newsreader-latin-opsz-normal.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="/${cssName}">
${facts ? jsonLd(facts) : ''}
</head>
<body class="${home ? 'is-home' : 'is-page'}">
<a class="skip" href="#main">${escape(t.nav.skip)}</a>
<header class="nav-shell">
  <nav class="pill" aria-label="${escape(site.brand)}">
    <a class="brand" href="${t.paths.home}">${LOGO}<span>${escape(site.brand)}</span></a>
    <div class="pill-links">
      ${sectionLink('features', t.nav.features)}
      ${sectionLink('how', t.nav.how)}
      ${sectionLink('pricing', t.nav.pricing)}
      ${sectionLink('contact', t.nav.contact)}
    </div>
    <div class="pill-actions">
      <a class="lang" href="${other.paths[key]}" hreflang="${other.lang}" lang="${other.lang}"><span class="lang-long">${escape(other.name)}</span><span class="lang-short" aria-hidden="true">${other.lang.toUpperCase()}</span></a>
      <a class="btn btn-pill" href="${site.appUrl}">${escape(t.nav.login)}${icon('arrow', 'icon icon-sm')}</a>
    </div>
  </nav>
</header>
<main id="main">
${body}
</main>
<footer class="foot">
  <div class="wrap">
    <div class="foot-top">
      <div class="foot-brand">
        <a class="brand brand-foot" href="${t.paths.home}">${LOGO}<span>${escape(site.brand)}</span></a>
        <p>${escape(site.product)}: ${escape(t.footer.tagline)}</p>
        <a class="btn btn-light" href="${signup()}">${fill(t.hero.primary)}${icon('arrow')}</a>
      </div>
      <nav class="foot-links" aria-label="${escape(t.footer.terms)}">
        ${sectionLink('features', t.nav.features)}
        ${sectionLink('how', t.nav.how)}
        ${sectionLink('pricing', t.nav.pricing)}
        ${sectionLink('contact', t.nav.contact)}
        ${GUIDES.map((g) => `<a href="${t.paths[g]}">${escape(t.guides.items[g].nav)}</a>`).join('\n        ')}
        <a href="${t.paths.terms}">${escape(t.footer.terms)}</a>
        <a href="${t.paths.privacy}">${escape(t.footer.privacy)}</a>
        <a href="${site.appUrl}">${escape(t.footer.login)}</a>
        <a href="${other.paths[key]}" hreflang="${other.lang}" lang="${other.lang}">${escape(other.name)}</a>
      </nav>
    </div>
    <div class="foot-bottom">
      <p>© ${new Date(site.legalUpdated).getFullYear()} ${value('legalName')}. ${escape(t.footer.rights)} ${value('town')}, ${value('country')}.</p>
      ${home ? `<p class="credits">${escape(t.footer.photos)}: ${credits}, Wikimedia Commons; ${escape(t.footer.cropped)}.</p>` : ''}
    </div>
  </div>
</footer>
</body>
</html>
`
}

// ------------------------------------------------------------------ the home page

function home(t) {
    const v = t.visual
    const f = t.features
    const head = (eyebrow, title, lead = '') => `<div class="section-head">
      <p class="eyebrow">${escape(eyebrow)}</p>
      <h2>${escape(title)}</h2>${lead ? `\n      <p class="lead">${fill(lead)}</p>` : ''}
    </div>`

    const showcaseArt = [
        `<div class="art art-pair">${phone('app-sell', f.shots.sell, 'phone-back')}${phone('app-pay', f.shots.pay, 'phone-front')}</div>`,
        `<div class="art art-single">${phone('app-deni', f.shots.deni)}</div>`,
        `<div class="art art-wide">${browser('app-overview', f.shots.overview)}</div>`,
        `<div class="art art-wide">${browser('app-closes', f.shots.closes)}</div>`,
    ]
    const showcaseIcons = ['coins', 'users', 'trend', 'store']
    const gridIcons = ['coins', 'box', 'shield', 'mobile']
    const stepIcons = ['sun', 'store', 'moon']

    const body = `
<section class="hero">
  <div class="hero-glow" aria-hidden="true"></div>
  <div class="wrap hero-grid">
    <div class="hero-copy">
      <p class="chip"><span class="chip-dot"></span>${escape(t.hero.eyebrow)}</p>
      <h1>${escape(t.hero.title)}</h1>
      <p class="lead">${escape(t.hero.lead)}</p>
      <div class="ctas">
        <a class="btn btn-brass" href="${signup()}">${fill(t.hero.primary)}${icon('arrow')}</a>
        <a class="btn btn-outline-light" href="${tel}">${icon('phone')}${fill(t.hero.secondary)}</a>
      </div>
      <p class="hero-note">${escape(t.hero.note)}</p>
      <ul class="points">
        ${t.hero.points.map((p) => `<li>${icon('check', 'icon icon-sm')}${escape(p)}</li>`).join('\n        ')}
      </ul>
    </div>
    <div class="hero-visual">
      ${phone('app-close', v.phoneAlt, 'phone-hero', true)}
      <div class="float float-a" aria-hidden="true">
        <span class="float-icon">${icon('trend')}</span>
        <span><small>${escape(v.sales[0])}</small><strong>${escape(v.sales[1])}</strong><small>${escape(v.sales[2])}</small></span>
      </div>
      <div class="float float-b" aria-hidden="true">
        <span class="float-icon float-icon-red">${icon('alert')}</span>
        <span><small>${escape(v.short[0])}</small><strong>${escape(v.short[1])}</strong><small>${escape(v.short[2])}</small></span>
      </div>
      <p class="app-note">${escape(v.appNote)}</p>
    </div>
  </div>
</section>

<section class="section story">
  <div class="wrap story-grid">
    <div class="collage reveal">
      ${picture('shopkeeper', { alt: t.story.photoAlt, width: 1000, height: 1250, widths: [560, 1000], sizes: '(min-width: 900px) 30rem, 80vw', cls: 'photo photo-main' })}
      ${picture('counter', { alt: t.story.photo2Alt, width: 1800, height: 1354, widths: [900, 1800], sizes: '(min-width: 900px) 20rem, 55vw', cls: 'photo photo-small' })}
    </div>
    <div class="story-copy reveal">
      <p class="eyebrow">${escape(t.story.eyebrow)}</p>
      <h2>${escape(t.story.title)}</h2>
      <p class="lead">${escape(t.story.lead)}</p>
    </div>
  </div>
</section>

<section class="band">
  <div class="wrap">
    <h2 class="reveal">${escape(t.problem.title)}</h2>
    <div class="pains">
      ${t.problem.items.map(([h, p], i) => `<div class="pain reveal"><span class="pain-no">0${i + 1}</span><h3>${escape(h)}</h3><p>${escape(p)}</p></div>`).join('\n      ')}
    </div>
  </div>
</section>

<section id="features" class="section">
  <div class="wrap">
    ${head(t.nav.features, f.title)}
    <div class="showcase">
      ${f.showcase.map(([h, p], i) => `<div class="show-row${i % 2 ? ' flip' : ''}">
        <div class="show-copy reveal">
          <span class="badge-icon">${icon(showcaseIcons[i])}</span>
          <h3>${escape(h)}</h3>
          <p>${escape(p)}</p>
        </div>
        ${showcaseArt[i].replace('class="art', 'class="reveal art')}
      </div>`).join('\n      ')}
    </div>
    <h3 class="more">${escape(f.more)}</h3>
    <div class="cards">
      ${f.grid.map(([h, p], i) => `<div class="card reveal"><span class="badge-icon">${icon(gridIcons[i])}</span><h3>${escape(h)}</h3><p>${escape(p)}</p></div>`).join('\n      ')}
    </div>
  </div>
</section>

<section id="how" class="section section-tint">
  <div class="wrap">
    ${head(t.nav.how, t.how.title)}
    <ol class="steps">
      ${t.how.steps.map(([h, p], i) => `<li class="reveal"><span class="step-icon">${icon(stepIcons[i])}<span class="step-no">${i + 1}</span></span><h3>${escape(h)}</h3><p>${escape(p)}</p></li>`).join('\n      ')}
    </ol>
    <div class="setup reveal">
      <div>
        <h3>${escape(t.how.setupTitle)}</h3>
        <p>${escape(t.how.setup)}</p>
      </div>
      <a class="btn btn-whatsapp" href="${whatsapp(t.contact.whatsappText)}">${whatsappIcon()}${escape(t.contact.whatsapp)}</a>
    </div>
  </div>
</section>

<section id="pricing" class="section">
  <div class="wrap">
    ${head(t.nav.pricing, t.pricing.title, t.pricing.lead)}
    <div class="plans">
      ${t.pricing.plans.map(([name, shops], i) => `<div class="plan${i === 1 ? ' plan-dark' : ''} reveal">
        <p class="plan-trial">${fill(t.pricing.trial)}</p>
        <h3>${escape(name)}</h3>
        <p class="plan-shops">${escape(shops)}</p>
        <ul>${t.pricing.includes.map((x) => `<li>${icon('check', 'icon icon-sm')}${escape(x)}</li>`).join('')}</ul>
        <p class="plan-price">${escape(t.pricing.price)}</p>
        <a class="btn ${i === 1 ? 'btn-brass' : 'btn-primary'}" href="${signup(PLAN_CODES[i])}">${escape(t.pricing.start)}${icon('arrow')}</a>
        <a class="plan-ask" href="${whatsapp(t.contact.priceText)}">${whatsappIcon('icon icon-sm')}${escape(t.pricing.cta)}</a>
      </div>`).join('\n      ')}
    </div>
  </div>
</section>

<section class="section section-tint">
  <div class="wrap faq-grid">
    <div class="faq-head reveal">
      <h2>${escape(t.faq.title)}</h2>
      <p class="lead">${escape(t.contact.lead)}</p>
      <a class="btn btn-whatsapp" href="${whatsapp(t.contact.whatsappText)}">${whatsappIcon()}${escape(t.contact.whatsapp)}</a>
    </div>
    <div class="faqs">
      ${t.faq.items.map(([q, a]) => `<details class="faq"><summary><span>${escape(q)}</span></summary><p>${fill(a)}</p></details>`).join('\n      ')}
    </div>
  </div>
</section>

<section class="section">
  <div class="wrap">
    ${head(t.guides.eyebrow, t.guides.title, t.guides.lead)}
    ${guideCards(t, GUIDES)}
  </div>
</section>

<section id="contact" class="contact-band">
  ${picture('agent', { alt: t.contact.photoAlt, width: 1800, height: 1200, widths: [900, 1800], sizes: '100vw', cls: 'contact-photo' })}
  <div class="wrap contact-inner">
    <div class="reveal">
      <p class="eyebrow">${escape(t.nav.contact)}</p>
      <h2>${escape(t.contact.title)}</h2>
      <p class="lead">${escape(t.contact.lead)}</p>
    </div>
    <div class="contacts">
      <a class="contact" href="${whatsapp(t.contact.whatsappText)}">${whatsappIcon()}<span><small>${escape(t.contact.whatsapp)}</small><strong>${escape(site.phoneDisplay)}</strong></span></a>
      <a class="contact" href="${tel}">${icon('phone')}<span><small>${escape(t.contact.call)}</small><strong>${escape(site.phoneDisplay)}</strong></span></a>
      <div class="contact contact-wide">${icon('mail')}<span><small>${escape(t.contact.email)}</small><strong>${value('email')}</strong></span></div>
      <div class="contact contact-wide">${icon('pin')}<span><small>${escape(t.contact.where)}</small><strong>${value('town')}, ${value('country')}</strong></span></div>
    </div>
  </div>
</section>`
    return page({ t, key: 'home', title: t.meta.title, description: plain(t.meta.description), body, home: true, facts: [
        {
            '@type': 'Organization', '@id': ORG_ID, name: site.brand, url: `${site.siteUrl}/`,
            logo: `${site.siteUrl}/icons/icon-512.png`, email: site.email, telephone: site.phone,
            address: { '@type': 'PostalAddress', addressLocality: site.town, addressCountry: 'KE' },
            areaServed: { '@type': 'Country', name: site.country },
        },
        { '@type': 'WebSite', '@id': `${site.siteUrl}/#website`, name: site.brand, alternateName: site.product, url: `${site.siteUrl}/`, inLanguage: LANGS.map((l) => l.lang), publisher: { '@id': ORG_ID } },
        // No price and no rating: neither is published yet, and inventing one would be a lie to searchers
        {
            '@type': 'SoftwareApplication', name: site.product, url: `${site.siteUrl}${t.paths.home}`, description: plain(t.meta.description),
            applicationCategory: 'BusinessApplication', operatingSystem: 'Any device with a web browser',
            image: `${site.siteUrl}/img/og.jpg`, publisher: { '@id': ORG_ID },
        },
    ] })
}

// ------------------------------------------------------------------ the guides

const GUIDE_ICONS = { pos: 'mobile', deni: 'users', stock: 'box', cash: 'coins' }
function guideCards(t, keys) {
    return `<div class="cards cards-guides">
      ${keys.map((k) => `<a class="card card-link" href="${t.paths[k]}"><span class="badge-icon">${icon(GUIDE_ICONS[k])}</span><h3>${escape(t.guides.items[k].nav)}</h3><p>${escape(t.guides.items[k].card)}</p><span class="card-more">${escape(t.guides.read)}${icon('arrow', 'icon icon-sm')}</span></a>`).join('\n      ')}
    </div>`
}

function guide(t, key) {
    const g = t.guides.items[key]
    const url = site.siteUrl + t.paths[key]
    const block = (p) => typeof p === 'string' ? `<p>${fill(p)}</p>`
        : p.ol ? `<ol>${p.ol.map((li) => `<li>${fill(li)}</li>`).join('')}</ol>` : `<ul>${p.ul.map((li) => `<li>${fill(li)}</li>`).join('')}</ul>`
    const shot = { pos: () => phone('app-sell', g.shotAlt), deni: () => phone('app-deni', g.shotAlt), stock: () => browser('app-overview', g.shotAlt), cash: () => phone('app-close', g.shotAlt) }[key]()
    const body = `
<header class="page-head">
  <div class="wrap narrow">
    <nav class="crumbs" aria-label="${escape(t.guides.eyebrow)}"><a href="${t.paths.home}">${escape(t.guides.home)}</a> <span aria-hidden="true">/</span> <span>${escape(g.nav)}</span></nav>
    <h1>${escape(g.title)}</h1>
    <p class="lead">${escape(g.lead)}</p>
  </div>
</header>
<article class="section legal-body">
  <div class="wrap narrow legal guide">
    ${g.sections.map(([h, ps], i) => `<section><h2>${escape(h)}</h2>${ps.map(block).join('')}</section>${i === 0 ? `
    <figure class="guide-shot${key === 'stock' ? ' guide-shot-wide' : ''}">${shot}<figcaption>${escape(t.visual.appNote)}</figcaption></figure>` : ''}`).join('\n    ')}
    <aside class="setup">
      <div>
        <h2>${escape(t.guides.ctaTitle)}</h2>
        <p>${fill(t.guides.ctaText)}</p>
      </div>
      <a class="btn btn-brass" href="${signup()}">${fill(t.hero.primary)}${icon('arrow')}</a>
    </aside>
    <h2>${escape(t.guides.questions)}</h2>
    ${g.faq.map(([q, a]) => `<details class="faq"><summary><span>${escape(q)}</span></summary><p>${fill(a)}</p></details>`).join('\n    ')}
  </div>
</article>
<section class="section section-tint">
  <div class="wrap">
    <div class="section-head"><h2>${escape(t.guides.more)}</h2></div>
    ${guideCards(t, GUIDES.filter((k) => k !== key))}
  </div>
</section>`
    return page({ t, key, title: g.metaTitle, description: plain(g.description), body, type: 'article', facts: [
        {
            '@type': 'Article', headline: g.title, description: plain(g.description), inLanguage: t.lang, mainEntityOfPage: url,
            image: `${site.siteUrl}/img/og.jpg`, datePublished: '2026-12-22', dateModified: site.contentUpdated,
            author: { '@type': 'Organization', name: site.brand, url: `${site.siteUrl}/` },
            publisher: { '@type': 'Organization', '@id': ORG_ID, name: site.brand, logo: `${site.siteUrl}/icons/icon-512.png` },
        },
        {
            '@type': 'BreadcrumbList', itemListElement: [
                { '@type': 'ListItem', position: 1, name: t.guides.home, item: site.siteUrl + t.paths.home },
                { '@type': 'ListItem', position: 2, name: g.nav, item: url },
            ],
        },
    ] })
}

// ------------------------------------------------------------------ terms and privacy

function legal(t, key) {
    const doc = t[key]
    const slug = (h, i) => `s${i + 1}`
    const para = (p) => typeof p === 'string' ? `<p>${fill(p)}</p>` : `<ul>${p.ul.map((li) => `<li>${fill(li)}</li>`).join('')}</ul>`
    const english = en.paths[key]
    const body = `
<header class="page-head">
  <div class="wrap narrow">
    <p class="eyebrow">${escape(site.product)}</p>
    <h1>${escape(doc.title)}</h1>
    <p>${escape(t.legal.updated)}: ${longDate(site.legalUpdated, t.lang)}</p>
  </div>
</header>
<article class="section legal-body">
  <div class="wrap narrow legal">
    ${t.legal.langNote ? `<p class="note">${escape(t.legal.langNote)} <a href="${english}" hreflang="en" lang="en">English</a></p>` : ''}
    <p>${escape(t.legal.draft)}</p>
    <nav class="toc" aria-label="${escape(doc.title)}"><ol>
      ${doc.sections.map(([h], i) => `<li><a href="#${slug(h, i)}">${escape(h)}</a></li>`).join('\n      ')}
    </ol></nav>
    ${doc.sections.map(([h, ps], i) => `<section id="${slug(h, i)}"><h2>${escape(h)}</h2>${ps.map(para).join('')}</section>`).join('\n    ')}
  </div>
</article>`
    return page({ t, key, title: `${doc.title} · ${site.brand}`, description: `${doc.title}: ${site.product}, ${site.brand}.`, body })
}

// ------------------------------------------------------------------ write everything

/**
 * In the visible text (not in attributes): names a browser's translator must leave alone, so "Duka Close" never
 * becomes "Shop Close", and M-Pesa, which must also never break at its hyphen. Amounts stay on one line too.
 */
const NAMES = /M-Pesa|Duka Close|DigiDuka|Pochi la Biashara/g
function keepWhole(html) {
    const at = html.indexOf('<body')
    if (at < 0) return html
    const body = html.slice(at).replace(/>([^<]*)</g, (_, text) => `>${text.replace(NAMES,
        (name) => `<span${name === 'M-Pesa' ? ' class="nw"' : ''} translate="no">${name}</span>`).replace(/(?:([+−]) )?KSh (?=\d)/g, (_, sign) => `${sign ? `${sign}&nbsp;` : ''}KSh&nbsp;`)}<`)
    return html.slice(0, at) + body
}

function write(path, html) {
    html = keepWhole(html)
    const file = join(OUT, path.endsWith('/') ? `${path}index.html` : path)
    mkdirSync(dirname(file), { recursive: true })
    writeFileSync(file, html)
}

for (const t of LANGS) {
    write(t.paths.home, home(t))
    write(t.paths.terms, legal(t, 'terms'))
    write(t.paths.privacy, legal(t, 'privacy'))
    for (const g of GUIDES) write(t.paths[g], guide(t, g))
}

write('/404.html', page({
    t: en, key: 'home', title: `${en.notFound.title} · ${site.brand}`, description: en.notFound.lead, noindex: true,
    body: `<header class="page-head"><div class="wrap narrow"><p class="eyebrow">404</p><h1>${escape(en.notFound.title)}</h1>
<p>${escape(en.notFound.lead)} <span lang="sw">${escape(sw.notFound.lead)}</span></p></div></header>
<section class="section"><div class="wrap narrow"><p class="ctas"><a class="btn btn-primary" href="/">${escape(en.notFound.back)}</a> <a class="btn btn-ghost" href="/sw/" lang="sw">${escape(sw.notFound.back)}</a></p></div></section>`,
}))

write('/robots.txt', `User-agent: *\nAllow: /\nSitemap: ${site.siteUrl}/sitemap.xml\n`)
write('/sitemap.xml', `<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">
${LANGS.flatMap((t) => Object.keys(t.paths).map((key) => `  <url><loc>${site.siteUrl}${t.paths[key]}</loc><lastmod>${key === 'terms' || key === 'privacy' ? site.legalUpdated : site.contentUpdated}</lastmod>${
    LANGS.map((l) => `<xhtml:link rel="alternate" hreflang="${l.lang}" href="${site.siteUrl}${l.paths[key]}"/>`).join('')}<xhtml:link rel="alternate" hreflang="x-default" href="${site.siteUrl}${en.paths[key]}"/></url>`)).join('\n')}
</urlset>
`)

console.log(`Built ${LANGS.reduce((n, t) => n + Object.keys(t.paths).length, 1)} pages into ${OUT}${unfilled.length ? ` (placeholders highlighted: ${unfilled.join(', ')})` : ''}`)
