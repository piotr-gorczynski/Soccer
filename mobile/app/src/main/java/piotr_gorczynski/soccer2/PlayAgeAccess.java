package piotr_gorczynski.soccer2;

/** Process-local access decision. No raw age signal or install identifier is retained. */
final class PlayAgeAccess {
    private static volatile boolean approved;
    private PlayAgeAccess() {}
    static boolean approved() { return approved; }
    static void allow() { approved = true; }
    static void reset() { approved = false; }
}
