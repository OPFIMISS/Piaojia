package cn.piaojia.book;

/** One instance per service. Elapsed time and live callbacks are local to this process. */
final class ServiceHealth {
    static final int UNAVAILABLE=-1, OFF=0, ON=1;
    private long waiting=-1;
    private long lastRequest=-1,lastReset=-1;

    static boolean granted(int manager,int setting,boolean attached){
        return attached||manager==ON||setting==ON;
    }
    String observe(long now,boolean ready,boolean enabled,boolean known,boolean settling){
        if(ready||!enabled)waiting=-1;
        if(ready)return "connected";
        if(!enabled)return settling?"checking":known?"off":"unknown";
        if(waiting<0)waiting=now;
        return now-waiting<6000?"connecting":"disconnected";
    }
    enum Request { NONE, BIND, RESET }
    Request request(long now,boolean listening,boolean granted,boolean connected,boolean canReset,boolean repair){
        if(!listening||!granted||connected)return Request.NONE;
        // Let the system finish a normal bind first. A stale Android 14+ registration may
        // ignore a plain rebind. Limit the reset to one attempt per minute.
        if(canReset&&(repair||waiting>=0&&now-waiting>=4500)&&(lastReset<0||now-lastReset>=60000)){
            lastReset=lastRequest=now;
            return Request.RESET;
        }
        if(lastRequest>=0&&now-lastRequest<3500)return Request.NONE;
        lastRequest=now;
        return Request.BIND;
    }
}
