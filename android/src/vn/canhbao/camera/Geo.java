package vn.canhbao.camera;

import java.util.*;

/** Cùng cách tính với core.js */
public class Geo {
  public static class Point {
    public long id; public double lat, lng; public Double heading; public String type; public int limit;
  }
  public static class Group { public double d; public List<Point> items; public String text; public int limit; }

  public static double distance(double la1, double lo1, double la2, double lo2) {
    double a = Math.sin(Math.toRadians(la2 - la1) / 2), b = Math.sin(Math.toRadians(lo2 - lo1) / 2);
    double x = a * a + Math.cos(Math.toRadians(la1)) * Math.cos(Math.toRadians(la2)) * b * b;
    return 2 * 6371000 * Math.asin(Math.sqrt(x));
  }
  public static double bearing(double la1, double lo1, double la2, double lo2) {
    double p1 = Math.toRadians(la1), p2 = Math.toRadians(la2), l = Math.toRadians(lo2 - lo1);
    double y = Math.sin(l) * Math.cos(p2);
    double x = Math.cos(p1) * Math.sin(p2) - Math.sin(p1) * Math.cos(p2) * Math.cos(l);
    return (Math.toDegrees(Math.atan2(y, x)) + 360) % 360;
  }
  static double angle(double a, double b) { return Math.abs(((a - b + 540) % 360) - 180); }

  static boolean ahead(double lat, double lng, Double heading, Point p, double range) {
    double d = distance(lat, lng, p.lat, p.lng);
    if (d > range) return false;
    if (heading == null) return true;
    if (d > 30 && angle(heading, bearing(lat, lng, p.lat, p.lng)) > 45) return false;
    return p.heading == null || angle(heading, p.heading) <= 60;
  }
  public static Group nextGroup(double lat, double lng, Double heading, List<Point> points, double range) {
    Point first = null; double best = 0;
    for (Point p : points) {
      double d = distance(lat, lng, p.lat, p.lng);
      if (ahead(lat, lng, heading, p, range) && (first == null || d < best)) { first = p; best = d; }
    }
    if (first == null) return null;
    Group g = new Group(); g.d = best; g.items = new ArrayList<>();
    for (Point p : points)
      if (distance(first.lat, first.lng, p.lat, p.lng) <= 50 && ahead(lat, lng, heading, p, range + 50)) g.items.add(p);
    g.items.sort(Comparator.comparingDouble(p -> distance(lat, lng, p.lat, p.lng)));
    LinkedHashSet<String> set = new LinkedHashSet<>();
    for (Point p : g.items) {
      set.add(p.type.replaceFirst("^Camera ", ""));
      if (p.limit > 0 && (g.limit == 0 || p.limit < g.limit)) g.limit = p.limit;
    }
    List<String> names = new ArrayList<>(set);
    String last = names.remove(names.size() - 1);
    g.text = "Camera " + (names.isEmpty() ? last : String.join(", ", names) + " và " + last);
    return g;
  }
}
