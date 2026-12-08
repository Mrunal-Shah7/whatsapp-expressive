// Prints the path data of the launcher icon's cookie (change 008, spec question 2): a nine-lobed scalloped circle
// in the adaptive icon's 108 x 108 viewport, r(θ) = 27 · (1 + 0.08 · cos 9θ) around (54, 54), first lobe up. Outer
// diameter 58.3, inside the 66 dp safe zone. The welcome mark's Cookie9Sided, drawn without MaterialShapes, which only
// core:designsystem may name (expressiveOptInCheck).
//
// The curve is cut at every lobe's peak and valley (18 pieces), each a cubic Bézier whose control points come from
// the curve's exact tangent (Hermite form), so the path stays short (lint's VectorPath).
//
//   node android/app/tools/make-launcher-icon.mjs
//
// Paste the output into the first path of res/drawable/ic_launcher_foreground.xml. Not run by the build.

const CENTRE = 54;
const RADIUS = 27;
const DEPTH = 0.08;
const LOBES = 9;
const PIECES = 2 * LOBES;

// θ = 0 points up: x = c + r sin θ, y = c − r cos θ.
function point(theta) {
  const r = RADIUS * (1 + DEPTH * Math.cos(LOBES * theta));
  return [CENTRE + r * Math.sin(theta), CENTRE - r * Math.cos(theta)];
}

function tangent(theta) {
  const r = RADIUS * (1 + DEPTH * Math.cos(LOBES * theta));
  const dr = -RADIUS * DEPTH * LOBES * Math.sin(LOBES * theta);
  return [dr * Math.sin(theta) + r * Math.cos(theta), -dr * Math.cos(theta) + r * Math.sin(theta)];
}

const fmt = ([x, y]) => `${Number(x.toFixed(1))},${Number(y.toFixed(1))}`;
const step = (2 * Math.PI) / PIECES;
let path = `M${fmt(point(0))}`;
for (let i = 0; i < PIECES; i += 1) {
  const a = i * step;
  const b = a + step;
  const [pa, ta, pb, tb] = [point(a), tangent(a), point(b), tangent(b)];
  const c1 = [pa[0] + (step / 3) * ta[0], pa[1] + (step / 3) * ta[1]];
  const c2 = [pb[0] - (step / 3) * tb[0], pb[1] - (step / 3) * tb[1]];
  path += `C${fmt(c1)} ${fmt(c2)} ${fmt(pb)}`;
}
console.log(`${path}Z`);
