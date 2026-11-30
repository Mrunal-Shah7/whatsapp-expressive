# System review

The source of truth for how the product behaves, one document per module. Read the module's document before
changing it, and update it in the same pull request. Template: [_template.md](_template.md). Rules:
[SDLC-GUIDE.md, 7.7](../../SDLC-GUIDE.md#77-docssystem-reviewnn-modulemd-how-a-module-behaves).

## Marks

Every statement carries one mark:

- **[confirmed]**: intended behaviour, said by the owner or the team;
- **[observed]**: seen in the running product or a real request, not yet confirmed as intended;
- **[tested]**: held by an automated test (name it);
- **[code]**: read in the code, not run;
- **[question]**: looks wrong, or two parts disagree; listed under "Questions" and in the index.

When a question is answered, write the answer into the review, re-mark the statement, and remove the question
from `docs/README.md`.

## Modules

The Android folders exist since the scaffold (TR-002); all but `app` and `core:model` are still empty.

| # | Module | Code it covers |
|---|---|---|
| 01 | [Onboarding and linking](01-onboarding-and-linking.md) | `android/feature/onboarding` |
| 02 | [Chat list and organization](02-chat-list-and-organization.md) | `android/feature/chats` |
| 03 | [Conversation and messaging](03-conversation-and-messaging.md) | `android/feature/conversation` |
| 04 | [Media, voice and expressions](04-media-voice-and-expressions.md) | `android/feature/mediaviewer`, `android/core/media`, media and voice parts of `feature/conversation` |
| 05 | [Chat info, groups and contacts](05-chat-info-groups-and-contacts.md) | `android/feature/chatinfo` |
| 06 | [Calls](06-calls.md) | `android/feature/calls`, `CallService` in `android/service` |
| 07 | [Updates (channels)](07-updates.md) | `android/feature/updates` |
| 08 | [Notifications and system integration](08-notifications-and-system.md) | `android/core/notifications`, `android/service`, `android/feature/share` |
| 09 | [Settings, privacy and security](09-settings-privacy-and-security.md) | `android/feature/settings`, `android/feature/lock`, `android/core/security` |
| 10 | [Platform](10-platform.md) | `rust/zapfast-ffi`, `core/zapfast` (item 2), `android/app`, `android/core/{bridge,model,data,designsystem,testing}`, `android/benchmark`, `scripts/`, `.github/workflows` |

Something that cuts across modules is described in the module that owns each part, with one line here saying
where its code lives.

## Status

2026-11-29, at setup, from the product documents only ([PRD](../../PRD.md), [TRD](../../TRD.md),
[DESIGN.md](../design/DESIGN.md)). **Nothing is built**: each review says what its module is for and what is
planned, and nothing more. No module has been walked by checklist. Folder paths in the table are the TRD §3 plan;
they become real when the scaffold (TR-002) lands. Cross-cutting: the design system and the data layer are in
[10 Platform](10-platform.md); each feature's review says what it uses.
