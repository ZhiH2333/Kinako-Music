import com.example.music.*;
import java.util.*;
class Offset15 {
 public static void main(String[] args){
  var raw=SongsKt.parseLrc("[00:01.00]A\n[00:05.00]B",0L);
  for(long offset:new long[]{-500,0,500}){
   var shifted=raw.stream().map(x->x.shifted(offset)).toList();
   long ui=-1,svc=-1;
   for(long t=4000;t<=6000;t++){
    if(ui<0 && SongsKt.activeLyricIndex(shifted,t)==1)ui=t;
    if(svc<0 && SongsKt.activeLyricIndex(raw,t+offset)==1)svc=t;
   }
   System.out.println("offset "+offset+" UI "+ui+" service "+svc);
  }
 }
}
