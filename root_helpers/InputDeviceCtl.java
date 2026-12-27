import java.lang.reflect.Method;
public final class InputDeviceCtl {
  public static void main(String[] args) throws Exception {
    boolean enable=args.length>0 && "enable".equals(args[0]);
    Class<?> sm=Class.forName("android.os.ServiceManager");
    Object binder=sm.getMethod("getService",String.class).invoke(null,"input");
    Class<?> ib=Class.forName("android.os.IBinder");
    Class<?> stub=Class.forName("android.hardware.input.IInputManager$Stub");
    Object im=stub.getMethod("asInterface",ib).invoke(null,binder);
    Class<?> imc=Class.forName("android.hardware.input.IInputManager");
    Method ids=imc.getMethod("getInputDeviceIds");
    Method get=imc.getMethod("getInputDevice",int.class);
    Method set=imc.getMethod(enable?"enableInputDevice":"disableInputDevice",int.class);
    for(int id:(int[])ids.invoke(im)){
      Object dev=get.invoke(im,id); if(dev==null)continue;
      String name=(String)dev.getClass().getMethod("getName").invoke(dev);
      String norm=name.trim().replaceAll("\\s+"," ");
      System.out.println(id+" ["+name+"]");
      boolean hit = norm.equals("Lenovo Tab Pen Pro 2 Mouse")
                 || norm.equals("Lenovo Tab Pen Pro Mouse")
                 || norm.equals("Lenovo Tab Pen Plus")
                 || norm.equals("Lenovo Tab Pen Pro");
      if(hit){
        set.invoke(im,id); System.out.println((enable?"enabled ":"disabled ")+id+" "+name);
      }
    }
  }
}
