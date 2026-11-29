package dev.minemods.worldlogic;
import java.io.Reader;
import java.util.*;
import com.google.gson.*;
import dev.minemods.worldlogic.api.WorldLogicAnimations.*;
/** Original bounded keyframe schema; no executable expressions. */
final class AnimationJson{
 private AnimationJson(){}
 static Clip parse(Reader reader){
  // Bound input before parsing, including untrusted addon-supplied data.
  StringBuilder text=new StringBuilder();char[] buffer=new char[4096];
  try{int n;while((n=reader.read(buffer))!=-1){if(text.length()+n>262144)throw new IllegalArgumentException("Clip JSON exceeds 256 Ki characters");text.append(buffer,0,n);}}catch(java.io.IOException ex){throw new IllegalArgumentException("Clip read",ex);}
  var o=JsonParser.parseString(text.toString()).getAsJsonObject();
  var tracks=o.getAsJsonObject("tracks");if(tracks.size()>64)throw new IllegalArgumentException("Too many tracks");
  List<Track> result=new ArrayList<>();
  for(var entry:tracks.entrySet()){
   JsonElement value=entry.getValue();JsonObject spec=value.isJsonObject()?value.getAsJsonObject():null;
   JsonArray frames=spec==null?value.getAsJsonArray():spec.getAsJsonArray("keyframes");
   if(frames==null||frames.size()>128)throw new IllegalArgumentException("Missing or excessive keyframes");
   BlendMode mode=spec!=null&&spec.has("blend")?BlendMode.valueOf(spec.get("blend").getAsString().toUpperCase(Locale.ROOT)):BlendMode.ADDITIVE;
   float weight=spec!=null&&spec.has("weight")?spec.get("weight").getAsFloat():1;
   int priority=spec!=null&&spec.has("priority")?spec.get("priority").getAsInt():0;
   List<Keyframe> keys=new ArrayList<>();
   for(var item:frames){var k=item.getAsJsonObject();float[] t=vec(k,"translation"),r=vec(k,"rotation"),s=vec(k,"scale_delta");
    var curve=k.has("curve")?Curve.valueOf(k.get("curve").getAsString().toUpperCase(Locale.ROOT)):Curve.LINEAR;
    keys.add(new Keyframe(k.get("tick").getAsFloat(),new Pose(t[0],t[1],t[2],r[0],r[1],r[2],s[0],s[1],s[2]),curve));
   }
   result.add(new Track(entry.getKey(),keys,mode,weight,priority));
  }
  return new Clip(o.get("length_ticks").getAsInt(),o.has("loop")&&o.get("loop").getAsBoolean(),o.has("fade_in")?o.get("fade_in").getAsInt():0,o.has("fade_out")?o.get("fade_out").getAsInt():0,result);
 }
 private static float[] vec(JsonObject k,String name){if(!k.has(name))return new float[3];var a=k.getAsJsonArray(name);if(a.size()!=3)throw new IllegalArgumentException(name+" must be a triple");return new float[]{a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat()};}
}
