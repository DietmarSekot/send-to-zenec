package at.zenec.sendto;

/** Separate entry point for navigation and share intents; no configuration settings. */
public final class ShareActivity extends MainActivity {
    @Override protected boolean shareEntry(){return true;}
}
