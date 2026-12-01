# Community Packs

Quick-access groups that can be published by one user and installed by another.
They are the sharing half of the home screen: a pack is a named set of sites
(6 in practice) that fills a `SiteGroup` in one tap.

## Where the code lives

| Concern | File |
|---|---|
| Pack model, storage, Supabase client | `app/src/main/java/apex/browser/ui/ios/home/CommunityPacksSheet.kt` |
| Curated (shipped) packs | `CURATED_COMMUNITY_PACKS` in the same file |
| Default groups on the home screen | `INITIAL_GROUPS` in `app/src/main/java/apex/browser/ui/ios/home/HomeScreen.kt` |
| Server-side policies | `docs/features/community-packs-rls.sql` |

## Data flow

* Packs the user created locally live in the `apex_community_packs` shared
  preferences as JSON.
* "Publish" POSTs the pack to the `community_packs` table of the Supabase
  project using the publishable (anon) key that is compiled into the APK.
* The sheet merges `CURATED_COMMUNITY_PACKS`, the local packs and the rows
  fetched from Supabase.

The publishable key is public by definition — anyone can extract it from the
APK. That makes the Row Level Security policies in
[`community-packs-rls.sql`](community-packs-rls.sql) the only real access
control. **Apply that file to the project**, otherwise every row in the table
can be edited or deleted by any client.

## Content rules

Apex must not ship, and must not accept, links to sites that redistribute films,
series, anime or live sport without a licence. Google Play treats that as
"facilitating unauthorised use of copyrighted content", and the developer of
record is the one who receives the strike — not the person who uploaded the
pack.

Two layers enforce it:

1. **Client guard rail** — `PackSafety.BLOCKED_DOMAINS` (same file) is checked
   on every upload (`PackSafety.validateUrl`) and on every cloud row when it is
   parsed (`SupabasePacksService.parsePacksJson`). A blocked site is dropped
   from the pack; a pack made only of blocked sites is hidden entirely.
2. **Human moderation** — the SQL file ships a `community_pack_reports` table
   and a review query you run weekly.

The blocklist is a guard rail, not a complete list. New mirrors appear
constantly, which is why the moderation pass exists.

## Curated packs

`CURATED_COMMUNITY_PACKS` only contains services that either own the rights to
what they stream or archive public-domain material. `verified = true` is
reserved for these: a cloud pack can never be verified, because there is no
identity to verify behind an anonymous insert.

## Adding a pack

1. Append a `CommunityPack` to `CURATED_COMMUNITY_PACKS`.
2. Keep every site on a service that is legal in the countries it targets.
3. Do not use `verified = true` for anything you have not checked by hand.
4. If the pack becomes the default for new installs, also update
   `INITIAL_GROUPS` in `HomeScreen.kt`.
