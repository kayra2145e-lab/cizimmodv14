package com.cizim;

/** rect: damga basılan alan {x, y, genişlik, yükseklik} (çizim pikselleri), yoksa null. */
public record Drawing(byte[] px, String hint, Kind kind, String preTarget, String owner, int[] rect) {
}
