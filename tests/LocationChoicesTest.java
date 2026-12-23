import com.jayflyhigh.marquee.home.LocationChoices;
import java.util.*;
public class LocationChoicesTest {
 static int n=0;
 static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);n++;}
 public static void main(String[] args){
  var rooms=Arrays.asList("Living Room","Bedroom","Dining Room","Home Theater","Back Porch");
  check(LocationChoices.display(rooms,"Living Room").equals(rooms),"Default/custom locations keep order");
  check(LocationChoices.selected("Living Room","living room"),"Selected room shown case-insensitively");
  check(!LocationChoices.selected("Bedroom","Living Room"),"Other room unselected");
  check(LocationChoices.display(rooms,"Guest Suite").get(5).equals("Guest Suite"),"Legacy saved location remains selectable");
  check(LocationChoices.display(Arrays.asList("Bedroom"," bedroom ",""),"Bedroom").equals(Arrays.asList("Bedroom")),"No duplicate or blank displayed rooms");
  check(LocationChoices.canonical(rooms," bedroom ").equals("Bedroom"),"Duplicate added name retains existing spelling");
  check(LocationChoices.canonical(rooms," Upstairs Loft ").equals("Upstairs Loft"),"Custom location names retained");
  check(LocationChoices.canonical(rooms,"  ").isEmpty(),"Blank new location rejected");
  check(LocationChoices.icon("Living Room").equals("sofa"),"Living room icon");
  check(LocationChoices.icon("Bedroom").equals("bed"),"Bedroom icon");
  check(LocationChoices.icon("Dining Room").equals("dining"),"Dining room icon");
  check(LocationChoices.icon("Home Theater").equals("screen"),"Cinema room icon");
  check(LocationChoices.icon("Back Porch").equals("outdoor"),"Outdoor location icon");
  check(LocationChoices.icon("Upstairs Loft").equals("room"),"Generic custom room icon");
  check(LocationChoices.display(Collections.emptyList(),"Bedroom").equals(Arrays.asList("Bedroom")),"Current room visible even with empty list");
  check(LocationChoices.restore(null).equals(Arrays.asList("Living Room","Bedroom","Dining Room")),"Fresh installs get original default rooms");
  List<String> savedRooms=new ArrayList<>(rooms);
  check(LocationChoices.remove(savedRooms," bedroom "),"Default location can be deleted case-insensitively");
  check(savedRooms.equals(Arrays.asList("Living Room","Dining Room","Home Theater","Back Porch")),"Delete only the selected room");
  check(!LocationChoices.restore(savedRooms).contains("Bedroom"),"Deleted default does not return on reload");
  check(LocationChoices.remove(savedRooms,"Home Theater"),"Custom room can be deleted");
  check(!LocationChoices.restore(savedRooms).contains("Home Theater"),"Deleted custom room does not return on reload");
  check(!LocationChoices.remove(savedRooms,"Garage"),"Unknown room does not affect list");
  check(LocationChoices.afterRemoval("Bedroom","Bedroom").isEmpty(),"Clear screening location if room deleted");
  check(LocationChoices.afterRemoval("bedroom","Bedroom").isEmpty(),"Clear case-insensitive references");
  check(LocationChoices.afterRemoval("Living Room","Bedroom").equals("Living Room"),"Preserve unrelated screening");
  check(LocationChoices.afterRemoval("","Bedroom").isEmpty(),"Unset screening remains unset");
  check(LocationChoices.display(savedRooms,LocationChoices.afterRemoval("Bedroom","Bedroom")).equals(savedRooms),"Deleted selected room not reinserted into chooser");
  for(String room:new ArrayList<>(savedRooms))LocationChoices.remove(savedRooms,room);
  check(LocationChoices.restore(savedRooms).isEmpty(),"Intentionally empty room list stays empty across restarts");
  check(LocationChoices.first(savedRooms).isEmpty(),"No crash or invented room when starting from empty list");
  check(LocationChoices.display(savedRooms,"").isEmpty(),"Empty chooser has no room rows");
  check(LocationChoices.label("").equals("Location not set"),"Unassigned screening gets clear UI and reminder label");
  String added=LocationChoices.canonical(savedRooms," Bedroom ");savedRooms.add(added);
  check(LocationChoices.first(savedRooms).equals("Bedroom"),"Deleted default may be explicitly re-added");
  check(LocationChoices.label(added).equals("Bedroom"),"Room label updates when a new room is chosen");
  System.out.println(n+" location chooser state, deletion, persistence and room icon checks passed.");
 }
}
