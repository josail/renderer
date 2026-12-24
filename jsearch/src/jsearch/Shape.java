/* This is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3 of the License.
 *
 * For a copy of the GNU General Public License, see <http://www.gnu.org/licenses/>.
 *
 * Info:DE
 * Geometrie für Jsearch und Extract: Linienabschnitte und Flächenmitten, damit auch Kacheln erfasst werden, in deren
 * Nähe kein Knoten liegt (lange Grenzlinien, Symbol und Name in der Mitte großer Flächen).
 * Aufgerufen von Jsearch.main() (Auswahl der Kacheln) und Extract.extractData() (Inhalt der Kacheldateien).
 *
 * Info:EN
 * Geometry for Jsearch and Extract: line segments and centres of areas, so that tiles without any node nearby are
 * found as well (long limits, symbol and name in the centre of large areas).
 * Called by Jsearch.main() (selection of tiles) and Extract.extractData() (content of the tile files).
 */

package jsearch;

import java.util.*;

import jsearch.Jsearch.MapBB;

public class Shape {

	/* one way: end nodes and the sums for the centre, weighted by length as in S57map.calcCentroid() of jrender */
	public static class Way {
		long first = 0;
		long last = 0;
		double lat = 0;
		double lon = 0;
		double arc = 0;

		boolean closed() {
			return (first == last) && (arc > 0);
		}
	}

	/* pts: lat, lon in degrees, null for missing nodes */
	public static Way way(List<Long> refs, List<double[]> pts) {
		Way way = new Way();
		if (refs.isEmpty())
			return way;
		way.first = refs.get(0);
		way.last = refs.get(refs.size() - 1);
		double[] prev = null;
		for (double[] pt : pts) {
			if ((prev != null) && (pt != null)) {
				double arc = Math.acos(Math.min(1.0, Math.cos(Math.toRadians(pt[1] - prev[1])) * Math.cos(Math.toRadians(pt[0] - prev[0]))));
				way.lat += (pt[0] + prev[0]) / 2 * arc;
				way.lon += (pt[1] + prev[1]) / 2 * arc;
				way.arc += arc;
			}
			if (pt != null)
				prev = pt;
		}
		return way;
	}

	/* centre of all given ways together, null if they have no length */
	public static double[] centre(Collection<Way> ways) {
		double lat = 0, lon = 0, arc = 0;
		for (Way way : ways) {
			lat += way.lat;
			lon += way.lon;
			arc += way.arc;
		}
		return (arc > 0) ? new double[] { lat / arc, lon / arc } : null;
	}

	/* possible centres of a multipolygon: of the whole relation and of each outer ring */
	public static List<double[]> centres(List<Way> outers, List<Way> inners) {
		List<double[]> list = new ArrayList<double[]>();
		List<Way> all = new ArrayList<Way>(outers);
		all.addAll(inners);
		list.add(centre(all));
		List<Way> rest = new ArrayList<Way>(outers);
		while (!rest.isEmpty()) {
			List<Way> ring = new ArrayList<Way>();
			HashSet<Long> ends = new HashSet<Long>();
			Way start = rest.remove(0);
			ring.add(start);
			ends.add(start.first);
			ends.add(start.last);
			boolean found = !start.closed();
			while (found) {
				found = false;
				for (Iterator<Way> it = rest.iterator(); it.hasNext();) {
					Way way = it.next();
					if (!way.closed() && (ends.contains(way.first) || ends.contains(way.last))) {
						ring.add(way);
						ends.add(way.first);
						ends.add(way.last);
						it.remove();
						found = true;
					}
				}
			}
			list.add(centre(ring));
		}
		list.removeAll(Collections.singleton(null));
		return list;
	}

	public static boolean inside(double[] pt, MapBB box) {
		return (pt[0] > box.minlat) && (pt[0] <= box.maxlat) && (pt[1] > box.minlon) && (pt[1] <= box.maxlon);
	}

	/* does the segment a-b touch the box? (Liang-Barsky); segments across the 180° meridian are left out */
	public static boolean crosses(double[] a, double[] b, MapBB box) {
		if ((a == null) || (b == null) || (Math.abs(a[1] - b[1]) > 180))
			return false;
		double t0 = 0, t1 = 1;
		double dlat = b[0] - a[0];
		double dlon = b[1] - a[1];
		double[] p = { -dlat, dlat, -dlon, dlon };
		double[] q = { a[0] - box.minlat, box.maxlat - a[0], a[1] - box.minlon, box.maxlon - a[1] };
		for (int i = 0; i < 4; i++) {
			if (p[i] == 0) {
				if (q[i] < 0)
					return false;
			} else if (p[i] < 0) {
				t0 = Math.max(t0, q[i] / p[i]);
			} else {
				t1 = Math.min(t1, q[i] / p[i]);
			}
		}
		return t0 <= t1;
	}
}
