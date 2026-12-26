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
  System.out.println("Parallel source, incremental delivery, failure isolation, early completion and cancellation checks passed.");
 }
}
