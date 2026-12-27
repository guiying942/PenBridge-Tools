import java.io.*;
import java.nio.*;
public final class PenCorner {
  static int rotation() throws Exception {
    Class<?> c=Class.forName("android.hardware.display.DisplayManagerGlobal");
    Object g=c.getMethod("getInstance").invoke(null);
    Object d=c.getMethod("getRealDisplay",int.class).invoke(g,0);
    return (Integer)d.getClass().getMethod("getRotation").invoke(d);
  }
  static double[] orient(double x,double y,int r){
    switch(r){case 1:return new double[]{y,1-x};case 2:return new double[]{1-x,1-y};case 3:return new double[]{1-y,x};default:return new double[]{x,y};}
  }
  static boolean match(double x,double y,double u,double v,long dt){
    double dx=x-u,dy=y-v;
    return x>=.94 && y>=.94 && dx>=.06 && dy>=.06 && dx/dy>.3 && dx/dy<3.3 && dt>=60 && dt<=1200;
  }
  public static void main(String[] args)throws Exception {
    if(args.length>0 && args[0].equals("test")){
      if(!match(.99,.99,.86,.85,350)||match(.5,.5,.3,.3,300)||match(.99,.99,.98,.75,300)||match(.99,.99,.8,.8,2500))throw new AssertionError();
      for(int r=0;r<4;r++){double[] p=orient(.2,.3,r);if(p[0]<0||p[1]<0)throw new AssertionError();}
      System.out.println("corner checks passed");return;
    }
    long last=0;
    while(true){
      String path=null;
      File[] nodes=new File("/sys/class/input").listFiles();
      if(nodes!=null)for(File n:nodes)if(n.getName().startsWith("event"))try{
        BufferedReader br=new BufferedReader(new FileReader(new File(n,"device/name")));String name=br.readLine();br.close();
        if("NVTCapacitivePen".equals(name)){path="/dev/input/"+n.getName();break;}
      }catch(IOException ignored){}
      if(path==null){Thread.sleep(1000);continue;}
      try(DataInputStream in=new DataInputStream(new FileInputStream(path))){
        System.out.println("corner listening "+path);
        byte[] buf=new byte[24];int x=0,y=0,r=0;boolean touching=false,active=false,rubber=false;
        double sx=0,sy=0;long start=0;
        while(true){
          in.readFully(buf);ByteBuffer b=ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN);
          long time=b.getLong()*1000+b.getLong()/1000;int type=b.getShort()&65535,code=b.getShort()&65535,value=b.getInt();
          if(type==3){if(code==0)x=value;else if(code==1)y=value;}
          if(type==1){if(code==321)rubber=value!=0;if(code==330)touching=value!=0;}
          if(type==0 && code==0){
            if(touching && !active){r=rotation();double[] p=orient(x/25600.0,y/38400.0,r);sx=p[0];sy=p[1];start=time;active=true;}
            else if(!touching && active){
              double[] p=orient(x/25600.0,y/38400.0,r);
              if(!rubber && time-last>1800 && match(sx,sy,p[0],p[1],time-start)){
                last=time;
                new ProcessBuilder("am","start","--windowingMode","5","-n","com.zui.notes/com.zui.notes.home.MainActivity","--ez","isRunningForeground","true","--ez","isStylusClick","true").redirectErrorStream(true).redirectOutput(new File("/data/local/tmp/pen-corner-launch.log")).start();
                System.out.println("corner launch rotation="+r);
              }
              active=false;
            }
          }
        }
      }catch(Exception e){System.out.println("corner reconnect "+e);Thread.sleep(500);}
    }
  }
}
