// Several devices at once. A lane is a whole lab of its own: sources, accounts, knobs, lines and clients, on ports a
// thousand higher than the lane before, so breaking a source for the iPhone leaves Windows alone. Only the Social backend
// is shared, and there every lane has its own people (ana@lab.test, ana@lane1.test).
export const LANES = { windows: 0, android: 1, phone: 1, iphone: 2, emulator: 3 };
const i = process.argv.indexOf('--on'), named = i > 0 ? process.argv[i + 1] : null;
/** The one device this process works for, when `--on` names just one. */
export const DEVICE = process.env.LAB_DEVICE || (named in LANES ? named : null);
export const LANE = +(process.env.LAB_LANE ?? LANES[DEVICE] ?? 0);
export const port = (p, lane = LANE) => p + lane * 1000, domain = LANE ? `lane${LANE}.test` : 'lab.test', mail = who => `${who}@${domain}`;
