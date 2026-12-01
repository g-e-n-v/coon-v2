package app.coon.vehicleprobe;
import android.app.Activity;
import android.car.Car;
import android.car.hardware.CarPropertyValue;
import android.car.hardware.property.CarPropertyManager;
import android.os.Bundle;
import android.util.Log;
import java.util.List;


public class VehicleProbe extends Activity {
  static final String TAG = "CoonVehicleProbe";
  static final int[] IDS = {
    0x21404000, // ADAS_HDC_CONTROL_ON
    0x2140208b, // DRIVE_AUTO_HOLD
    0x21402001, // DRIVE_ESC_ON
    0x21402069, // BODY_LIGHT_DOME_ON
    0x214020c7, // BODY_WIRELESS_CHARGING_ON
    0x2140a160, // HDC_SWITCH_STATUS
    0x2140a161, // AUTO_HOLD_SWITCH_STATUS
    0x2140a206, // AUTO_HOLD_OPERATION_REQUEST
    553979904, // BCM_FUNC_LIGHT_ATMOSPHERE_LAMPS logical
    557850729, // BODY_LIGHT_DOME_ON raw
    537265152, // AUTO_HOLD logical
    537265408, // HDC logical
    537002752, // ESC logical
    637600000, // WPC logical
  };

  void log(String m) { Log.i(TAG, m); }

  void probe(CarPropertyManager mgr, int id) {
    StringBuilder sb = new StringBuilder("0x" + Integer.toHexString(id) + " ");
    try {
      CarPropertyValue<?> v = mgr.getProperty(Object.class, id, 0);
      if (v == null) sb.append(" GETraw=null");
      else sb.append(" raw=[st=").append(v.getStatus()).append(" val=").append(v.getValue())
             .append(" (").append(v.getValue() == null ? "null" : v.getValue().getClass().getSimpleName()).append(")]");
    } catch (Throwable e) { sb.append(" GETrawERR=").append(e.getClass().getSimpleName()).append(":").append(e.getMessage()); }
    try {
      CarPropertyValue<Integer> v = mgr.getProperty(Integer.class, id, 0);
      if (v == null) sb.append(" GETint=null");
      else sb.append(" int=[st=").append(v.getStatus()).append(" val=").append(v.getValue()).append("]");
    } catch (Throwable e) { sb.append(" GETintERR=").append(e.getClass().getSimpleName()).append(":").append(e.getMessage()); }
    log(sb.toString());
  }

  public void onCreate(Bundle s) {
    super.onCreate(s);
    try {
      Car car = Car.createCar(this);
      CarPropertyManager mgr = (CarPropertyManager) car.getCarManager(Car.PROPERTY_SERVICE);
      log("uid=" + android.os.Process.myUid());
      for (int id : IDS) probe(mgr, id);
      car.disconnect();
    } catch (Throwable e) {
      log("FATAL " + e);
    }
    log("END");
    finish();
  }
}
