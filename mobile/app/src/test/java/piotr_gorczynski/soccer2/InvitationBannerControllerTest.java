package piotr_gorczynski.soccer2;
import android.os.Looper;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import static piotr_gorczynski.soccer2.InvitationBannerController.Mode.*;
@RunWith(RobolectricTestRunner.class)
@Config(application=android.app.Application.class,sdk=34)
public class InvitationBannerControllerTest {
 static class Read {final Consumer<InvitationBannerController.Reply> ok;final Consumer<String> fail;Read(Consumer<InvitationBannerController.Reply> a,Consumer<String>b){ok=a;fail=b;}}
 static class Watch {final Consumer<String> status,fail;boolean closed;Watch(Consumer<String>a,Consumer<String>b){status=a;fail=b;}}
 static class Source implements InvitationBannerController.Source {
  final List<Read> reads=new ArrayList<>();final List<Watch>watches=new ArrayList<>();
  public void fetch(String id,Consumer<InvitationBannerController.Reply>ok,Consumer<String>fail){reads.add(new Read(ok,fail));}
  public InvitationBannerController.Stop watch(String id,Consumer<String>status,Consumer<String>fail){Watch w=new Watch(status,fail);watches.add(w);return()->w.closed=true;}
  void reply(int n,String status,long expiry,long now){reads.get(n).ok.accept(new InvitationBannerController.Reply(status,false,expiry,now,"cup"));}
  void pending(int n){reply(n,"pending",400000,100000);}
 }
 final Source s=new Source();final List<String>consumed=new ArrayList<>();
 final InvitationBannerController c=new InvitationBannerController(s,x->{},consumed::add,List.of());
 void advance(int seconds){shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds));}
 @Test public void liveCancellationClearsFocusAndAllObsoleteWork(){
  c.open("one");s.pending(0);assertEquals(PENDING,c.state().mode());s.watches.get(0).status.accept("cancelled");
  assertEquals(HIDDEN,c.state().mode());assertNull(c.state().id());assertTrue(s.watches.get(0).closed);assertEquals(List.of("one"),consumed);
  s.pending(0);s.reads.get(0).fail.accept("network");advance(60);assertEquals(HIDDEN,c.state().mode());assertEquals(1,s.reads.size());
 }
 @Test public void anotherDeviceCancelsBeforeInitialReadFinishes(){c.open("one");s.watches.get(0).status.accept("cancelled");s.pending(0);advance(31);assertEquals(HIDDEN,c.state().mode());}
 @Test public void expiredResponseNeverBecomesConnectionError(){c.open("one");s.reply(0,"expired",90000,100000);advance(60);assertEquals(EXPIRED,c.state().mode());assertTrue(s.watches.get(0).closed);assertEquals(1,s.reads.size());}
 @Test public void expiryWinsOverDelayedPendingResponseAndNetworkTimeout(){c.open("one");s.watches.get(0).status.accept("expired");s.pending(0);s.reads.get(0).fail.accept("network");advance(60);assertEquals(EXPIRED,c.state().mode());}
 @Test public void acceptedResponseIgnoresMissingOrPastOriginalClock(){c.open("one");s.reply(0,"accepted",0,0);advance(3600);assertEquals(HIDDEN,c.state().mode());assertTrue(c.consumedIds().contains("one"));}
 @Test public void acceptanceGameplayAndMenuReturnDoNotRestoreFocus(){c.open("one");s.pending(0);c.accepted("one");c.stop();advance(600);c.open("one");assertEquals(HIDDEN,c.state().mode());assertEquals(1,s.reads.size());}
 @Test public void acceptedSnapshotWinsOverDelayedClockResponse(){c.open("one");s.watches.get(0).status.accept("accepted");s.pending(0);advance(600);assertEquals(HIDDEN,c.state().mode());}
 @Test public void pendingResponseWithServerExpiredDeadlineIsTerminal(){c.open("one");s.reply(0,"pending",90000,100000);advance(60);assertEquals(EXPIRED,c.state().mode());}
 @Test public void genuineUnresolvedRequestTimesOutAndLateResponseIsIgnored(){c.open("one");advance(31);assertEquals(ERROR,c.state().mode());s.pending(0);assertEquals(ERROR,c.state().mode());assertTrue(s.watches.get(0).closed);}
 @Test public void retryReplacesSubscriptionAndOldCallbacksCannotOverwrite(){c.open("one");advance(31);c.retry();s.pending(1);s.reads.get(0).fail.accept("network");s.watches.get(0).status.accept("cancelled");advance(2);assertEquals(PENDING,c.state().mode());assertFalse(s.watches.get(1).closed);c.stop();}
 @Test public void countdownZeroReconcilesAcceptedServerInsteadOfGuessingExpiry(){c.open("one");s.reply(0,"pending",101000,100000);advance(1);assertEquals(LOADING,c.state().mode());assertEquals(2,s.reads.size());s.reply(1,"accepted",101000,200000);advance(31);assertEquals(HIDDEN,c.state().mode());}
 @Test public void unresolvedDeadlineCheckCanReportRealNetworkFailure(){c.open("one");s.reply(0,"pending",101000,100000);advance(1);s.reads.get(1).fail.accept("network");assertEquals(ERROR,c.state().mode());c.retry();s.reply(2,"expired",101000,200000);advance(60);assertEquals(EXPIRED,c.state().mode());}
 @Test public void newInvitationAfterTerminalIsNotOverwrittenByOldTimeout(){c.open("one");s.reply(0,"expired",90000,100000);c.open("two");s.pending(1);s.pending(0);advance(31);assertEquals(PENDING,c.state().mode());assertEquals("two",c.state().id());c.stop();}
 @Test public void newerNotificationWinsOverOldInflightResponse(){c.open("one");c.open("two");s.pending(1);s.reply(0,"expired",0,0);s.watches.get(0).status.accept("cancelled");assertEquals(PENDING,c.state().mode());assertEquals("two",c.state().id());c.stop();}
 @Test public void lateAcceptanceCannotConsumeNewerNotification(){c.open("one");s.pending(0);c.open("two");s.pending(1);c.accepted("one");assertEquals(PENDING,c.state().mode());assertEquals("two",c.state().id());assertEquals(List.of("one"),consumed);c.stop();}
 @Test public void backgroundForegroundDisposesOldListenerAndReconciles(){c.open("one");s.pending(0);c.stop();assertTrue(s.watches.get(0).closed);advance(20);c.open("one");s.reply(1,"cancelled",0,0);s.pending(0);assertEquals(HIDDEN,c.state().mode());assertTrue(s.watches.get(1).closed);}
 @Test public void activityRecreationPreservesConsumedAcceptance(){c.open("one");s.pending(0);c.accepted("one");c.stop();Source fresh=new Source();var restored=new InvitationBannerController(fresh,x->{},x->{},c.consumedIds(),c.expiredIds());restored.open("one");advance(600);assertEquals(HIDDEN,restored.state().mode());assertTrue(fresh.reads.isEmpty());}
 @Test public void processRecreationReadsAcceptedBeforeCheckingOldDeadline(){Source fresh=new Source();var restored=new InvitationBannerController(fresh,x->{},x->{},List.of());restored.open("one");fresh.reply(0,"accepted",100,100000);advance(31);assertEquals(HIDDEN,restored.state().mode());}
 @Test public void knownExpirySurvivesRecreationAndOfflineForegroundWithoutPolling(){c.open("one");s.reply(0,"expired",90000,100000);c.stop();c.open("one");assertEquals(1,s.reads.size());Source fresh=new Source();var restored=new InvitationBannerController(fresh,x->{},x->{},c.consumedIds(),c.expiredIds());restored.open("one");advance(60);assertEquals(EXPIRED,restored.state().mode());assertTrue(fresh.reads.isEmpty());}
 @Test public void listenerFailureAllowsRetryButCannotOverwriteLaterTerminal(){c.open("one");s.pending(0);s.watches.get(0).fail.accept("network");assertEquals(ERROR,c.state().mode());c.retry();s.reply(1,"cancelled",0,0);s.watches.get(1).fail.accept("network");c.retry();advance(60);assertEquals(HIDDEN,c.state().mode());assertEquals(2,s.reads.size());}
 @Test public void missingInvitationHasStableUnavailableNotTimeout(){c.open("one");s.watches.get(0).status.accept("missing");advance(60);assertEquals(UNAVAILABLE,c.state().mode());}
}
