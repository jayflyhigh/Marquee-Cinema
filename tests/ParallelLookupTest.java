import com.jayflyhigh.marquee.home.ParallelLookup;
import java.util.*;
import java.util.concurrent.*;

public class ParallelLookupTest {
 static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
 public static void main(String[] args)throws Exception{
  CountDownLatch slowStarted=new CountDownLatch(1),slowStopped=new CountDownLatch(1);
  List<String> got=new ArrayList<>();
  long start=System.nanoTime();
  ParallelLookup.<String>collect(Arrays.asList(
   publish->{slowStarted.countDown();try{Thread.sleep(20000);}finally{slowStopped.countDown();}},
   publish->{check(slowStarted.await(2,TimeUnit.SECONDS),"slow source actually starts");publish.accept("fast");}
  ),6000,value->{got.add(value);return true;});
  check(got.equals(Arrays.asList("fast")),"fast result wins independently of slow source");
  check(TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)<3000,"did not wait for slow source");
  check(slowStopped.await(2,TimeUnit.SECONDS),"slow request interrupted after success");
  got.clear();
  CountDownLatch cardSeen=new CountDownLatch(1);
  ParallelLookup.<String>collect(Arrays.asList(
   publish->{publish.accept("card");check(cardSeen.await(3,TimeUnit.SECONDS),"card delivered before detail finished");publish.accept("detail");},
   publish->{throw new java.io.IOException("site unavailable");},
   publish->{publish.accept("rating");}
  ),5000,value->{got.add(value);if(value.equals("card"))cardSeen.countDown();return false;});
  check(got.containsAll(Arrays.asList("card","detail","rating"))&&got.indexOf("card")<got.indexOf("detail"),"incremental source results and isolated failures");
  got.clear();start=System.nanoTime();
  ParallelLookup.<String>collect(Arrays.asList(
   publish->{publish.accept("fuzzy match");},
   publish->{Thread.sleep(10000);publish.accept("late");}
  ),5000,150,value->{got.add(value);return false;});
  check(got.equals(Arrays.asList("fuzzy match"))&&TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)<3000,"bounded settle window");
  ThreadPoolExecutor shared=new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(8));
  CountDownLatch entered=new CountDownLatch(2),stopped=new CountDownLatch(2);
  java.util.concurrent.atomic.AtomicInteger queued=new java.util.concurrent.atomic.AtomicInteger();
  List<ParallelLookup.Source<String>> stale=new ArrayList<>();
  for(int i=0;i<2;i++)stale.add(publish->{entered.countDown();try{Thread.sleep(10000);}finally{stopped.countDown();}});
  for(int i=0;i<2;i++)stale.add(publish->{queued.incrementAndGet();publish.accept("stale");});
  Thread coordinator=new Thread(()->ParallelLookup.collectOn(shared,stale,12000,0,value->false));
  coordinator.start();check(entered.await(2,TimeUnit.SECONDS),"first generation occupied bounded workers");
  coordinator.interrupt();coordinator.join(2000);
  check(!coordinator.isAlive()&&stopped.await(2,TimeUnit.SECONDS),"cancelled generation releases workers");
  got.clear();
  check(ParallelLookup.<String>collectOn(shared,Collections.singletonList(publish->publish.accept("latest")),2000,0,value->{got.add(value);return false;}),"latest generation completes on same pool");
  check(got.equals(Collections.singletonList("latest"))&&shared.getLargestPoolSize()<=2,"bounded source pool delivers latest generation");
  shared.shutdownNow();
  System.out.println("Parallel source, incremental delivery, failure isolation, early completion, bounded generation and cancellation checks passed.");
 }
}
