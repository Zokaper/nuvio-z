// What `--on` can name: one device, or two with a plus. `android+iphone`: Ana, who hosts, on Android, and Ben, who joins, on the iPhone.
import { LANES } from './lane.mjs';
export const parts = d => d.split('+'), isPair = d => d.includes('+');
export const known = d => parts(d).length < 3 && parts(d).every(p => p in LANES) && !(isPair(d) && hands(d).length < 2 && !parts(d).includes('windows'));
/** The phones it needs. Each exists once, so two runs that share one take turns. */
export const hands = d => [...new Set(parts(d).filter(p => p !== 'windows').map(p => p === 'phone' ? 'android' : p))];
/** The lane it runs in: that of the phone that joins, or else of the phone that hosts. */
export const laneOf = d => LANES[parts(d).filter(p => p !== 'windows').at(-1) || 'windows'];
