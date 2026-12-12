# Shop Page Implementation Plan

This plan follows the supplied shop page reference. Each chunk should be implemented and tested before starting the next one.

## Target flow

```text
Shop tab
  -> category list
  -> tap a category
  -> product list for that category
  -> tap a product
  -> product details
  -> back returns to the previous list and restores its position/filter
```

The shared header and footer remain visible throughout the shop flow. The shop page uses the local database first, with server refreshes handled by the existing synchronization layer.

## Chunks

### Chunk 1 — Shop page shell — complete

- Make the Shop footer tab open a real shop screen.
- Keep the new compact header and page title `فروشگاه`.
- Add the light page background and scrolling content area.
- Add the shop search field, filter button, and filter chips: `همه`, `جدید`, `تخفیف`.
- Add empty, loading, and error states.
- Do not connect product data yet; use a clear temporary state only where required.

Done when: the screen matches the reference layout and scrolling does not collide with the footer or Android navigation bar.

### Chunk 2 — Local database category queries — complete

- Add typed category and product data access methods around the existing SQLite database.
- Read category records and their cached image references.
- Define stable sorting and an explicit fallback for categories without images.
- Expose loading state through a repository or ViewModel.

Done when: the shop screen can render categories entirely from the local database without network access.

### Chunk 3 — Category list UI — complete

- Render category cards like the reference: right aligned Persian name, right-side image, left navigation chevron.
- Add spacing, rounded borders, image sizing, and RTL behavior.
- Add the category list empty state.
- Make tapping a card open the product list for that category.

Done when: every cached category is visible and category navigation works.

### Chunk 4 — Product query and category filtering — complete

- Add local product queries by category ID.
- Support the `همه`, `جدید`, and `تخفیف` filters.
- Define how “new” and “discount” are detected from the backend product fields.
- Use cached local images and a placeholder when an image is unavailable.

Done when: selecting a category and changing filters produce the expected local product set.

### Chunk 5 — Product list UI — complete

- Build the product cards and product list layout from the product reference data.
- Add product name, code, image, price or call-for-price state, discount state, and stock state according to the real API fields.
- Add list loading, empty, and error states.
- Keep the search and filter controls usable while scrolling.

Done when: products are readable on Samsung A14 sized screens and the list works without network access.

### Chunk 6 — Search and paging — complete

- Search by product display ID using the local database.
- Convert Persian and Arabic numerals to English digits before searching, regardless of keyboard layout.
- Use numbered product pages defined by the backend.
- Preserve the current query, filter, category, and page when navigating back.
- Add first, previous, next, and last navigation only if the final product count and UX require visible page buttons; otherwise use lazy loading.

Done when: search and paging work predictably and do not reset when returning from a product.

### Chunk 7 — Product details and back navigation — complete

- Add the product details screen.
- Show all useful cached product fields, images, availability, pricing, and call-for-price information.
- Add the cart action only after the cart data model is defined.
- Use Android back navigation and an in-app back control consistently.

Done when: category -> product list -> product details -> back restores the exact previous list state.

### Chunk 8 — Cart integration — complete

- Add a local cart table with product ID, quantity, selected options, and timestamps.
- Add and remove cart actions from product details.
- Calculate the cart badge from the local cart table.
- Hide the badge when the cart is empty.

Done when: the header cart badge reflects the number of items and survives app restarts.

### Chunk 9 — Refresh and synchronization behavior — partial

- Keep the initial login download and local database import.
- Add a safe refresh path for catalog data without deleting the user’s cart.
- Update changed products and images.
- Handle deleted or unavailable products gracefully.
- Keep account-specific records isolated.

Done when: the app can refresh catalog data and remain usable offline with the last successful data.

### Chunk 10 — Device verification and cleanup — pending

- Test on the Samsung A14 layout and at least one smaller Android screen.
- Verify RTL text, image scaling, system navigation insets, keyboard behavior, and Android back navigation.
- Verify no footer overlap and no crash with empty database, missing images, failed network, or a large catalog.
- Remove temporary placeholder states and update the APK version.

Done when: the complete shop flow is usable from login through product details and back navigation.

## Backend and local data assumptions

The current backend endpoints mapped for this work are:

- `GET /api/categories.php`
- `GET /api/products.php?catalog=1`
- `GET /api/product-series-catalog.php`
- `GET /api/factories.php`
- `GET /api/car-models.php?all=1`

The local database stores downloaded server collections, image references, and distinct cart items. The shop UI queries the database first so it remains usable when the backend is temporarily unreachable.

## Current implementation status

- Categories, products, images, backend `new/off` badges, backend pricing, filters, product details, numbered local pages, Android back navigation, and the distinct-product cart badge are implemented.
- Product-series kits are cached with their category and member-product IDs, shown alongside individual products in category results, and can be opened to view their parts and added as kits to the cart.
- Existing installs without a cached product-series response repeat the initial catalog sync once so kits become available without clearing the cart.
- The remaining work is a refresh action that updates catalog data without clearing the cart, then device verification on the Samsung A14 and one smaller screen.
- The numbered pages use the complete locally cached catalog. The backend still controls product badge and price fields; a future server-paged download can be added if the catalog becomes too large for the initial cache.

## Decisions to confirm before dependent chunks

These are the only points that can materially change implementation:

1. Confirmed: tapping `فروشگاه` opens the category list; `صفحه اصلی` remains separate.
2. Confirmed: product lists use numbered backend pages.
3. Confirmed: the backend product records define the `جدید` and `تخفیف` badges.
4. Confirmed: show the backend price when available; show `قیمت تماس` only when the backend `call_for_price` flag is true.
5. Confirmed: the cart badge counts distinct products.
6. Confirmed: the filter button opens factory, car model, and category filters.

## Execution order

Start with Chunk 1. After each chunk, build the APK and review the result on the emulator or Samsung A14 before continuing.
