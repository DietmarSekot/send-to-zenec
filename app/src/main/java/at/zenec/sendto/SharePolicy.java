package at.zenec.sendto;

/** Automatic actions are scoped to a new explicit share, never to restoration or retries. */
final class SharePolicy {
    private boolean attempted;
    void newShare(){attempted=false;}
    void restore(){attempted=true;}
    boolean shouldStart(boolean compact,boolean enabled,boolean valid,boolean idle){
        if(!compact||!enabled||!valid||!idle||attempted)return false;
        attempted=true;return true;
    }
    static boolean shouldClose(boolean compact,boolean enabled,boolean acknowledged){
        return compact&&enabled&&acknowledged;
    }
}
