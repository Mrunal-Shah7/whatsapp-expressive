# Build note: "Get code" blocked after a changed number (TR-069)

Branch `fix/get-code-after-changed-number`, from `main`. Built 2026-12-23; merged as PR 103, `162c07e`.

## Problem

On Link, with a pairing code asked for but not there yet, changing the phone number left "Get code" blocked, with its
loading indicator and "Asking WhatsApp for a code…", until an error came or the pairing session ended. Found by the
review of spec 027; nobody had reported it.

## Cause

A changed number makes the screen refuse the code that arrives for the old one (`LinkViewModel.accepts`). It was refused
before the request was marked as answered (`onIncomingCode`), so the screen went on waiting for it.

## Change

- **`feature:onboarding`:**
  - `LinkViewModel.kt`: a refused code that answers the request on its way ends the waiting. A code refused because it
    was dismissed before does not: the core reports each code twice, and the second report can come after the next
    request was sent.
  - "Get code" still waits for that answer. Freed at once, it could show the old number's code as the new one's.
- **Docs:** system review 01.

## How it was checked

- **Commands:** `spotlessCheck detekt lint test verifyRoborazziDebug`: `BUILD SUCCESSFUL`; 877 tests in 123 classes, 0
  failures.
- **New test:** `LinkViewModelTest.aNumberChangedDuringARequestCanBeAskedFor`; it failed before the fix.
- **Hands-on:** none, see below.

- **The branch's review:** no fault found in the fix; 4 small points, all fixed.

## Found while building

- The core's answers carry no number, so two requests at once can still be mixed up (TR-070, older than this change).

## Not checked

- On the phone: Link shows only before linking, and the OnePlus is linked. The test plays the core's states.
- A number changed while the answer is an error: the error for the old number is still shown, as before.

## Way back

Revert the merge. Nothing is stored.
