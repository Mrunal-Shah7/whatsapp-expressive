#!/usr/bin/env node
// Downloads Roboto Flex and the Material Symbols Rounded icons at pinned commits, checks them, and writes them into
// core:designsystem's resources (change 005, plan step 2). No dependencies.
//
//   node fetch-assets.mjs <googleFontsSha> <materialIconsSha> <scratchDir>
//
// <scratchDir> must be a new, empty folder outside the repository: raw downloads land there first. The only edit made
// to the icons is removing `android:tint` (an AppCompat attribute this project does not have; Compose tints anyway).

import fs from 'node:fs';
import path from 'node:path';
import crypto from 'node:crypto';
import { fileURLToPath } from 'node:url';

// DESIGN.md §9's 136 names, plus the three call-log icons DESIGN.md §11 uses (spec 005, "Icons"), plus the two
// status icons of onboarding's link and Home screens (change 007), plus the video player's mute and the inline
// player's full-screen button (change 019).
const ICONS = `add add_a_photo add_call add_comment add_photo_alternate add_reaction admin_panel_settings archive
arrow_back arrow_drop_down arrow_forward attach_file autorenew ballot battery_charging_full bedtime block
bluetooth_audio bolt brightness_high bug_report calendar_month call call_end cameraswitch campaign celebration chat
check check_circle checklist chevron_right close cloud_off content_copy counter_1 crop_rotate delete description
directions_bike done done_all donut_large download drag_indicator edit emoji_events emoji_people event expand_more
favorite fingerprint flag folder_zip format_size forward forward_10 gavel group_add hd hiking history how_to_reg image
info inventory_2 ios_share keep keyboard keyboard_arrow_down keyboard_arrow_up keyboard_return label landscape
lightbulb link link_off local_cafe location_on lock mark_chat_unread mic mic_off mood more_horiz more_vert movie
music_note my_location notes notifications notifications_off open_in_new pause person person_add person_pin pets
phone_android phone_missed photo_camera photo_library picture_as_pdf picture_in_picture_alt pin play_arrow qr_code_2
replay_10 reply restaurant save schedule screen_rotation search select_all send sentiment_excited
sentiment_very_satisfied settings settings_suggest share smartphone sports_soccer star sticky_note_2 sync thumb_up
timer tune verified videocam visibility visibility_off volume_up vpn_lock wallpaper
call_received call_made call_missed
wifi_off error
volume_off open_in_full`.split(/\s+/).filter(Boolean);

// Names the design uses whose Android files live under another name: in the Material Symbols font the two are one
// glyph (U+E60F), so the mocks show the same icon.
const SOURCE_NAME = { bluetooth_audio: 'bluetooth_searching' };

const FONT_PATH = 'ofl/robotoflex/RobotoFlex[GRAD,XOPQ,XTRA,YOPQ,YTAS,YTDE,YTFI,YTLC,YTUC,opsz,slnt,wdth,wght].ttf';

const [fontsSha, iconsSha, scratch] = process.argv.slice(2);
if (!/^[0-9a-f]{40}$/.test(fontsSha ?? '') || !/^[0-9a-f]{40}$/.test(iconsSha ?? '') || !scratch) {
  console.error('usage: node fetch-assets.mjs <googleFontsSha> <materialIconsSha> <scratchDir>');
  process.exit(2);
}
if (new Set(ICONS).size !== 143) throw new Error(`expected 143 distinct icon names, got ${new Set(ICONS).size}`);

const moduleDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const res = path.join(moduleDir, 'src', 'main', 'res');
const thirdParty = path.join(moduleDir, 'third_party');
const generated = path.join(moduleDir, 'src/main/kotlin/com/xenostar/zapfast/core/designsystem/generated');
fs.mkdirSync(scratch, { recursive: true });
if (fs.readdirSync(scratch).length) throw new Error(`${scratch} is not empty`);

const sha256 = (buf) => crypto.createHash('sha256').update(buf).digest('hex');
const raw = (repo, sha, file) =>
  `https://raw.githubusercontent.com/google/${repo}/${sha}/${file.split('/').map(encodeURIComponent).join('/')}`;

async function get(url, dest) {
  const r = await fetch(url);
  if (!r.ok) throw new Error(`${r.status} ${url}`);
  const buf = Buffer.from(await r.arrayBuffer());
  fs.mkdirSync(path.dirname(dest), { recursive: true });
  fs.writeFileSync(dest, buf);
  return buf;
}

const sums = [];

// The font.
const font = await get(raw('fonts', fontsSha, FONT_PATH), path.join(scratch, 'font.ttf'));
if (font.readUInt32BE(0) !== 0x00010000) throw new Error('the font is not a TrueType file');
sums.push(['google/fonts', FONT_PATH, sha256(font)]);
const ofl = await get(raw('fonts', fontsSha, 'ofl/robotoflex/OFL.txt'), path.join(scratch, 'OFL.txt'));
sums.push(['google/fonts', 'ofl/robotoflex/OFL.txt', sha256(ofl)]);

// The icons, a few at a time.
const icons = [];
for (const name of ICONS) {
  for (const [suffix, out] of [['_24px', ''], ['_fill1_24px', '_filled']]) {
    const src = SOURCE_NAME[name] ?? name;
    icons.push({ name, file: `symbols/android/${src}/materialsymbolsrounded/${src}${suffix}.xml`, out });
  }
}
for (let i = 0; i < icons.length; i += 12) {
  await Promise.all(icons.slice(i, i + 12).map(async (icon) => {
    icon.buf = await get(raw('material-design-icons', iconsSha, icon.file), path.join(scratch, icon.file));
  }));
}
const license = await get(raw('material-design-icons', iconsSha, 'LICENSE'), path.join(scratch, 'LICENSE'));
sums.push(['google/material-design-icons', 'LICENSE', sha256(license)]);

// Check, edit and copy.
fs.mkdirSync(path.join(res, 'font'), { recursive: true });
fs.mkdirSync(path.join(res, 'drawable'), { recursive: true });
fs.mkdirSync(thirdParty, { recursive: true });
fs.mkdirSync(generated, { recursive: true });
fs.copyFileSync(path.join(scratch, 'font.ttf'), path.join(res, 'font', 'roboto_flex.ttf'));
fs.copyFileSync(path.join(scratch, 'OFL.txt'), path.join(thirdParty, 'OFL.txt'));
fs.copyFileSync(path.join(scratch, 'LICENSE'), path.join(thirdParty, 'MATERIAL-SYMBOLS-LICENSE'));
let tinted = 0;
for (const icon of icons) {
  const text = icon.buf.toString('utf8');
  if (!/^\s*(<\?xml[^>]*>\s*)?<vector[\s>]/.test(text)) throw new Error(`${icon.file} is not a vector drawable`);
  const edited = text.replace(/\s+android:tint="[^"]*"/g, () => { tinted += 1; return ''; });
  fs.writeFileSync(path.join(res, 'drawable', `zap_ic_${icon.name}${icon.out}.xml`), edited);
  sums.push(['google/material-design-icons', icon.file, sha256(icon.buf)]);
}

// SOURCES.md.
const today = new Date().toISOString().slice(0, 10);
fs.writeFileSync(path.join(thirdParty, 'SOURCES.md'), `# Third-party files in core:designsystem

Downloaded on ${today} by \`tools/fetch-assets.mjs\` (change 005, TR-027).

| What | Source | Commit | Licence |
|---|---|---|---|
| \`src/main/res/font/roboto_flex.ttf\` | \`google/fonts\`, \`${FONT_PATH}\` | \`${fontsSha}\` | SIL Open Font License 1.1 (\`OFL.txt\`) |
| \`src/main/res/drawable/zap_ic_*.xml\` (${icons.length} files, ${ICONS.length} icons, outlined and filled) | \`google/material-design-icons\`, \`symbols/android/<name>/materialsymbolsrounded/<name>_24px.xml\` and \`<name>_fill1_24px.xml\` | \`${iconsSha}\` | Apache License 2.0 (\`MATERIAL-SYMBOLS-LICENSE\`) |

\`zap_ic_bluetooth_audio*\` come from \`bluetooth_searching\`: the design's name has no Android files of its own; in the
Material Symbols font both names are the glyph U+E60F.

Edit made: \`android:tint\` removed from the icons (${tinted} attributes), because it names an AppCompat attribute this
project does not have. Nothing else was changed. SHA-256 of each file as downloaded:

\`\`\`
${sums.map(([repo, file, sum]) => `${sum}  ${repo}/${file}`).join('\n')}
\`\`\`
`);

// ZapIcons.kt.
const pascal = (name) => name.split('_').map((p) => p[0].toUpperCase() + p.slice(1)).join('');
fs.writeFileSync(path.join(generated, 'ZapIcons.kt'), `// Generated by core/designsystem/tools/fetch-assets.mjs. Do not edit by hand.
package com.xenostar.zapfast.core.designsystem.generated

import androidx.annotation.DrawableRes
import com.xenostar.zapfast.core.designsystem.R

/** One Material Symbols Rounded icon, outlined (at rest) and filled (selected, active or primary; DESIGN §9). */
class ZapIcon(
    @param:DrawableRes val outlined: Int,
    @param:DrawableRes val filled: Int,
)

/** The ${ICONS.length} icons the design uses (DESIGN §9 and §11). */
object ZapIcons {
${ICONS.map((n) => `    val ${pascal(n)} = ZapIcon(R.drawable.zap_ic_${n}, R.drawable.zap_ic_${n}_filled)`).join('\n')}
}
`);

console.log(`font ${font.length} bytes; ${icons.length} icon files; ${tinted} tint attributes removed`);
