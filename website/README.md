# DigiDuka website

The public site at https://digiduka.co.ke: what Duka Close is, how to start, and the terms and privacy policy.
It is plain HTML and one stylesheet, with no JavaScript, no cookies, no analytics and nothing loaded from other sites.
The app itself lives at https://close.digiduka.co.ke and is not part of this folder.

## Where things are

| File | What it holds |
| --- | --- |
| `site.json` | Facts used on every page: name, phone, email, town, trial length, the numbers in the legal text |
| `content/en.js` | Every English word on the site |
| `content/sw.js` | The same in Swahili, in the same shape |
| `content/guides.en.js`, `content/guides.sw.js` | The guide pages: POS, deni, stock, balancing cash. Written for what shop owners search for |
| `style.css` | The look, using the app's colours and fonts |
| `build.mjs` | Turns the above into `dist/` (Node 20 or newer, nothing to install) |
| `static/` | Fonts (with their licences), icons and pictures (`static/img/`), copied as they are |
| `Dockerfile`, `Caddyfile` | The image that serves `dist/` behind the front Caddy |

## Building and looking at it

```sh
node build.mjs                 # writes dist/ and lists any [PLACEHOLDER] still in site.json
python3 -m http.server -d dist 8080   # then open http://localhost:8080
node build.mjs --check         # also fails while a placeholder is left: the image build runs this
```

A placeholder shows on the page with a yellow highlight, so nothing unfinished looks finished.

## Changing words

Change the English in `content/en.js` and the Swahili in `content/sw.js` together.
If one language has a section, list item or question that the other does not, the build stops and names it.
Text can hold simple HTML (`<strong>`, `<a>`) and `{names}` from `site.json`, for example `{phoneDisplay}` or `{trialDays}`.

The terms and privacy policy are drafts. A promise written there (how long logs are kept, when data is deleted,
notice before a price change) is a promise to customers. Change the number in `site.json` only once the business
really works that way, and change `legalUpdated` to the date of the change.

## Being found on Google

- Every page has its own title and description (`meta` in the content files, `metaTitle` and `description` in the guides),
  a link to the same page in the other language, and facts for search engines (JSON-LD, written by `build.mjs`).
  Those facts must be true: there is no price or rating in them because none is published.
- To add a guide: an entry in `guides.items` and in `paths`, in both languages, then its key in `GUIDES` and
  `GUIDE_ICONS`, and its picture in `guide()`, all in `build.mjs`. The sitemap and the links follow by themselves.
- Do not change the address of a page that is already live: Google and other sites point to it.
- Change `contentUpdated` in `site.json` when the words really change. It is the date the sitemap gives.

## Pictures

All pictures are WebP files in `static/img/`, already cropped and compressed; the build copies them as they are.

- `app-*.webp` are real screens of Duka Close, taken in a browser against a demo shop ("Mama Njeri Stores", the
  dev seed, with a day of made-up sales). If the app's screens change a lot, take them again the same way:
  phone screens at 390 × 844 at 2× (saved 780 wide), owner screens at 1100 × 700 at 2× (saved 1400 wide).
- `shopkeeper-*`, `counter-*` and `agent-*` (and `og.jpg`, the picture shown when the site is shared) are
  photos from Wikimedia Commons under CC BY-SA licences. Their licences need the credit line that `build.mjs`
  writes in the home page footer (`PHOTOS`). Keep it while the photos are used, and if a photo is replaced,
  change its credit too.
- Photos of real DigiDuka customers in their own shops, taken with their written permission, would be better
  than these, and would need no credit.

The page never loads anything from another site, so a new picture must be copied into `static/img/` too.
The server only allows pictures, styles and fonts from the site itself.

## Publishing

CI builds the site on every push. Once `site.json` has no placeholders left, a push to master also publishes
the image `ghcr.io/<owner>/duka-site:<commit>`. The app's own build and deploy never wait for the website.
