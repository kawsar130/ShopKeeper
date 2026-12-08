# Spec: Feature name in plain words

Copy this file to `docs/specs/short-feature-name.md` and fill in every section. Write "None" where a section does not apply, and say why in one line, so a reader knows it was considered. Delete the guidance in *italics* as you go.

## Status
Draft | Agreed (YYYY-MM-DD) | Built in #NN | Dropped (why)

## Problem
*What the shop owner or staff cannot do today, or what goes wrong, and how often. One or two short paragraphs. Describe the problem, not the solution.*

## Users and roles
*Who uses it and what each one may do. Check all three:*
- **Owner:**
- **Staff (collaborator):**
- **Demo Mode** (shop id empty or starting with `DEMO`, never syncs):

## Out of scope
*What this spec deliberately does not cover, so nobody builds it by accident. Name the ideas you set aside and where they would go instead.*

## UX
*The screens a user sees. For each screen or dialog:*
- **Where it lives:** the destination (`ui/navigation/Destinations.kt`), and the screen it opens from.
- **States:** loading, empty, content, error, offline, and what a staff member sees that differs from the owner.
- **Actions:** every tap, as the `Action`s the ViewModel will handle (ADR-0007 part 3).
- **Messages:** the snackbars and inline errors, with their kind (Success, Error, Info).
- **Strings to add:** every new user-facing text, in English. Bengali and Spanish come with the PR ([add a string](../playbooks/add-a-string.md)).
- **Sketch:** a rough layout, a screenshot of a similar screen, or a short description. Use the shared components ([design system](../architecture/design-system.md)).

## Data
- **Room:** new or changed entities and columns, and the migration. Any `@Entity` change follows the [Room migration playbook](../playbooks/add-a-room-migration.md); a new optional product field follows [add a product field](../playbooks/add-a-product-field.md).
- **Firestore:** new paths or fields, and the `firestore.rules` change (who may read and write, types, limits). Any change to the Firestore data model or `firestore.rules` (new collections, changed or removed fields) needs an ADR first ([AGENTS.md section 6](../../AGENTS.md#6-change-only-with-an-adr)), except a new optional product field, which follows its playbook.
- **Sync:** how the change reaches other phones of the same shop, what happens when two phones change the same thing offline, and which wins. Stock is merged as deltas ([data and sync](../architecture/data-and-sync.md), ADR-0006); changing that merge model, or how pending changes are pushed and confirmed, needs a new ADR first.
- **Older app versions:** what happens when a phone with the previous version reads or writes data this feature creates.

## Money and languages
- **Money:** every amount is a `Long` in minor units, converted only through `MinorUnits` and `FormatUtils` (AGENTS.md rule 1). Name any new amount, and how it is rounded if it is computed.
- **Languages:** text that changes with numbers uses plurals or format strings, never joined pieces. Money and percentages go through `FormatUtils` (US digits until P2-10 moves them to the app language); dates use the app language ([languages and formatting](../architecture/i18n.md)). Note any text that is long in Bengali or Spanish.

## Acceptance criteria
*A checklist a reviewer can tick by using the app. Each line is one observable behaviour, including the offline, staff and Demo Mode cases.*
- [ ]
- [ ]

## Test plan
- **Unit:** pure logic (validators, calculations) and its edge cases.
- **ViewModel:** one test per `Action`, the effects, and the state after process death (ADR-0007 parts 8 and 10).
- **Compose interaction:** the main actions on the screen (ADR-0007 part 10, P2-18).
- **Repository and sync:** writes, conflicts, offline then online.
- **Screenshots:** the stateless screen in light and dark; Bengali and Spanish where text length matters; tablet where the layout changes ([screenshot tests](../playbooks/record-screenshots.md)).
- **Rules:** `firestore-tests/` cases for the owner, staff, a stranger and a signed-out user, if `firestore.rules` changes.
- **Migration:** a case in `AppDatabaseMigrationTest`, if the Room schema changes.
- **On a device:** what only a person can check (sign-in, rotation, a slow network).

## Rollout
- **Version:** whether it needs a new `versionCode` on its own, or ships with the next release ([make a release](../playbooks/make-a-release.md)).
- **Compatibility:** whether phones of the same shop on the older version keep working while some update. If not, how that is handled.
- **Turning it off:** whether the feature can be hidden or reverted without losing data.

## Open questions
*Decisions not made yet, each with who decides. A spec moves to Agreed when this list is empty or every item has an owner and a default.*
-

## Links
*The ADR, if a structural decision was made; related specs; findings in `docs/modernization/findings.md`; the PR that builds it.*
