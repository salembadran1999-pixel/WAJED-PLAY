package com.goldeniptv.player.notifications;

import org.junit.Test;
import static org.junit.Assert.*;

public class LiveRouteTest {
    private static final String A="https://a.example", B="https://b.example/panel";
    private static final String PATH="/live/user/pass/8.ts";
    @Test public void acceptsOnlyCrossCheckedRoutes() {
        assertEquals(B+PATH,LiveRoute.target(true,2,3,3,B,B+"/",A,A+PATH));
        assertNull(LiveRoute.target(false,2,3,3,B,B,A,A+PATH));
        assertNull(LiveRoute.target(true,2,2,2,B,B,A,A+PATH));
        assertNull(LiveRoute.target(true,2,3,4,B,B,A,A+PATH));
        assertNull(LiveRoute.target(true,2,3,3,B,A,A,A+PATH));
        assertNull(LiveRoute.target(true,2,3,3,B,B,A,A+".invalid"+PATH));
        assertNull(LiveRoute.target(true,2,3,3,B,B,A,A+"/movie/u/p/1.mp4"));
        for(String bad:new String[]{"http://b.example","https://u@b.example","https://b.example?q","https://b.example/#x","file:///tmp/x"})
            assertNull(LiveRoute.target(true,2,3,3,bad,bad,A,A+PATH));
    }
    @Test public void boundedRetryAndRestore() {
        LiveRoute s=new LiveRoute();
        assertTrue(s.retry()); assertFalse(s.retry());
        assertTrue(s.begin()); assertTrue(s.waiting());
        assertTrue(s.restore()); assertFalse(s.proof());
        assertFalse(s.begin()); assertFalse(s.retry()); assertFalse(s.restore());
    }
    @Test public void notifyOnceAfterProof() {
        LiveRoute s=new LiveRoute();
        assertFalse(s.proof()); assertTrue(s.begin()); assertTrue(s.proof());
        assertFalse(s.proof()); assertFalse(s.waiting()); assertTrue(s.restore());
    }
    @Test public void rejectUnknownDevices() {
        assertFalse(LiveRoute.pilot(true,"other")); assertFalse(LiveRoute.pilot(false,"other"));
        assertFalse(LiveRoute.pilot(true,null));
    }
}
