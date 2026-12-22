package at.zenec.sendto;
public class SharePolicyTest {
    private static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        SharePolicy p=new SharePolicy();
        p.newShare();
        check(!p.shouldStart(false,true,true,true),"Launcher/detailed mode must never auto-send");
        check(!p.shouldStart(true,false,true,true),"Manual mode must never auto-send");
        check(!p.shouldStart(true,true,false,true),"Address without confirmed GPS must not send");
        check(!p.shouldStart(true,true,true,false),"Busy import must not send");
        check(p.shouldStart(true,true,true,true),"Valid completed import may auto-send once");
        check(!p.shouldStart(true,true,true,true),"No automatic retry after failure");
        p.newShare();check(p.shouldStart(true,true,true,true),"New share can send");
        p.restore();check(!p.shouldStart(true,true,true,true),"Restoration must not auto-send");
        check(SharePolicy.shouldClose(true,true,true),"Close confirmed compact transfer");
        check(!SharePolicy.shouldClose(true,true,false),"Do not close unsuccessful transfer");
        check(!SharePolicy.shouldClose(true,false,true),"Respect close preference");
        check(!SharePolicy.shouldClose(false,true,true),"Never close full interface automatically");
        System.out.println("SharePolicyTest: passed");
    }
}
