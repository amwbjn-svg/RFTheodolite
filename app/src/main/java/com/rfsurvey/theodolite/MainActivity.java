package com.rfsurvey.theodolite;
import android.app.*;import android.os.*;import android.content.*;import android.content.pm.PackageManager;import android.graphics.*;import android.hardware.Camera;import android.hardware.GeomagneticField;import android.hardware.Sensor;import android.hardware.SensorEvent;import android.hardware.SensorEventListener;import android.hardware.SensorManager;import android.location.*;import android.view.*;import android.widget.*;import android.provider.MediaStore;import java.util.Locale;

public class MainActivity extends Activity implements SensorEventListener, LocationListener, SurfaceHolder.Callback {
 OrientationEventListener orientationListener;
 int deviceAngle = OrientationEventListener.ORIENTATION_UNKNOWN;
 int sensorAngle;
 boolean capturing;
 SensorManager sm; LocationManager lm; Location fix; Camera camera; SurfaceView preview; HUD hud; FrameLayout root; float az,el,roll; int accuracy=-1; boolean measured=false; double targetAz=180,targetEl=50; boolean target=false; String status="Waiting for sensors"; float[] matrix=new float[9];
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(128);root=new FrameLayout(this);preview=new SurfaceView(this);root.addView(preview);preview.getHolder().addCallback(this);hud=new HUD();root.addView(hud);hud.setContentDescription("Tap camera view to capture a photo");hud.setOnClickListener(v -> capture());Button toolsButton = new Button(this);
 toolsButton.setText("Tools");
 FrameLayout.LayoutParams controls = new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
 controls.bottomMargin = Math.round(12 * getResources().getDisplayMetrics().density);
 root.addView(toolsButton, controls);
 toolsButton.setOnClickListener(v -> showTools());
 root.setOnApplyWindowInsetsListener((v, insets) -> {
   android.graphics.Insets gestures = insets.getMandatorySystemGestureInsets();
   android.graphics.Insets bars = insets.getStableInsets();
   android.graphics.Insets area = android.graphics.Insets.max(gestures, bars);
   DisplayCutout cut = insets.getDisplayCutout();
   v.setPadding(Math.max(area.left,cut==null?0:cut.getSafeInsetLeft()), Math.max(area.top,cut==null?0:cut.getSafeInsetTop()), Math.max(area.right,cut==null?0:cut.getSafeInsetRight()), Math.max(area.bottom,cut==null?0:cut.getSafeInsetBottom()));
   return insets;
 });
 setContentView(root);root.requestApplyInsets();
 offset = getPreferences(MODE_PRIVATE).getFloat("headingOffset",0);
 sm=(SensorManager)getSystemService(SENSOR_SERVICE);lm=(LocationManager)getSystemService(LOCATION_SERVICE);orientationListener = new OrientationEventListener(this) {
   public void onOrientationChanged(int angle) {
     if (angle != ORIENTATION_UNKNOWN) deviceAngle = ((angle + 45) / 90 * 90) % 360;
   }
 };requestPermissions(new String[]{"android.permission.CAMERA","android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION"},1);}
 @Override protected void onResume(){super.onResume();orientationListener.enable();Sensor s=sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);if(s!=null)sm.registerListener(this,s,SensorManager.SENSOR_DELAY_GAME);else status="Rotation sensor unavailable";location();if(preview.getHolder().getSurface().isValid())openCamera();}
 void location(){try{if(checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")==PackageManager.PERMISSION_GRANTED){lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,this);}}catch(Exception e){status="GPS unavailable";}}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);location();openCamera();}
 @Override protected void onPause(){super.onPause();orientationListener.disable();sm.unregisterListener(this);lm.removeUpdates(this);closeCamera();}
 @Override public void onLocationChanged(Location l){fix=l;hud.invalidate();}
 @Override public void onAccuracyChanged(Sensor s,int a){accuracy=a;}
 @Override public void onSensorChanged(SensorEvent e){SensorManager.getRotationMatrixFromVector(matrix,e.values);double east=-matrix[2],north=-matrix[5],up=-matrix[8];az=(float)((Math.toDegrees(Math.atan2(east,north))+360)%360);el=(float)Math.toDegrees(Math.asin(Math.max(-1,Math.min(1,up))));int rotation=getWindowManager().getDefaultDisplay().getRotation();float[] r=new float[9];int x=SensorManager.AXIS_X,y=SensorManager.AXIS_Y;if(rotation==1){x=SensorManager.AXIS_Y;y=SensorManager.AXIS_MINUS_X;}if(rotation==2){x=SensorManager.AXIS_MINUS_X;y=SensorManager.AXIS_MINUS_Y;}if(rotation==3){x=SensorManager.AXIS_MINUS_Y;y=SensorManager.AXIS_X;}SensorManager.remapCoordinateSystem(matrix,x,y,r);roll=(float)Math.toDegrees(Math.atan2(r[6],r[7]));measured=true;hud.invalidate();}
 float offset;
 double magneticAz() { return (az + offset + 360.0) % 360.0; }
 double trueAz(){if(fix==null)return magneticAz();return (magneticAz()+new GeomagneticField((float)fix.getLatitude(),(float)fix.getLongitude(),(float)fix.getAltitude(),System.currentTimeMillis()).getDeclination()+360)%360;}
 void openCamera(){if(camera!=null||!preview.getHolder().getSurface().isValid()||checkSelfPermission("android.permission.CAMERA")!=PackageManager.PERMISSION_GRANTED)return;try{int id=0;Camera.CameraInfo info=new Camera.CameraInfo();for(int i=0;i<Camera.getNumberOfCameras();i++){Camera.getCameraInfo(i,info);if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}}camera=Camera.open(id);Camera.getCameraInfo(id,info);sensorAngle=info.orientation;int rot=getWindowManager().getDefaultDisplay().getRotation()*90;camera.setDisplayOrientation((info.orientation-rot+360)%360);camera.setPreviewDisplay(preview.getHolder());camera.startPreview();}catch(Exception e){closeCamera();status="Camera unavailable";}}
 void closeCamera(){capturing=false;if(camera!=null){camera.release();camera=null;}} public void surfaceCreated(SurfaceHolder h){openCamera();}public void surfaceChanged(SurfaceHolder h,int f,int w,int z){closeCamera();openCamera();}public void surfaceDestroyed(SurfaceHolder h){closeCamera();}
 static final String[] DIRECTIONS = {"N","NE","E","SE","S","SW","W","NW"};
 String direction(double degrees) {
   return DIRECTIONS[((int)Math.floor(degrees / 45.0 + 0.5)) % DIRECTIONS.length];
 }
 String coordinates(Location point) {
   return String.format(Locale.US, "Lat %.6f   Lon %.6f", point.getLatitude(), point.getLongitude());
 }
 String fmt(double n){return String.format(Locale.US,"%.1f",n);} EditText field(LinearLayout l,String hint,String val){EditText e=new EditText(this);e.setHint(hint);e.setText(val);e.setInputType(8194|4096);l.addView(e);return e;} LinearLayout fields(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,12,24,12);return l;}
 void targetDialog(){LinearLayout l=fields();EditText a=field(l,"True azimuth (degrees)",""+targetAz),e=field(l,"Elevation (degrees)",""+targetEl);new AlertDialog.Builder(this).setTitle("Target look angles (true north)").setView(l).setNegativeButton("Off",(d,w)->{target=false;hud.invalidate();}).setPositiveButton("Set",(d,w)->{try{double aa=Double.parseDouble(a.getText().toString()),ee=Double.parseDouble(e.getText().toString());if(!Double.isFinite(aa)||!Double.isFinite(ee)||aa<0||aa>=360||Math.abs(ee)>90)throw new Exception();targetAz=aa;targetEl=ee;target=true;hud.invalidate();}catch(Exception ex){toast("Invalid angles");}}).show();}
 void clearance(){LinearLayout l=fields();EditText d=field(l,"Horizontal distance (ft)","60"),h=field(l,"Antenna reference height (ft)","4"),a=field(l,"Elevation angle (degrees)","50"),m=field(l,"Safety margin (ft)","0");new AlertDialog.Builder(this).setTitle("Obstruction clearance (level ground)").setView(l).setPositiveButton("Calculate",(x,y)->{try{double dd=Double.parseDouble(d.getText().toString()),hh=Double.parseDouble(h.getText().toString()),aa=Double.parseDouble(a.getText().toString()),mm=Double.parseDouble(m.getText().toString());if(dd<0||hh<0||mm<0||Math.abs(aa)>=90||!Double.isFinite(dd+hh+aa+mm))throw new Exception();double result=hh+dd*Math.tan(Math.toRadians(aa))-mm;new AlertDialog.Builder(this).setMessage("Maximum obstruction height: "+fmt(result)+" ft\nUse the lowest relevant aperture ray for full-dish clearance, not trailer height alone.").setPositiveButton("OK",null).show();}catch(Exception ex){toast("Invalid inputs");}}).setNegativeButton("Cancel",null).show();}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}

 double cameraHeight = 5;
 double horizontalRange = Double.NaN;

 void showTools() {
   final boolean ready = measured;
   final float sight = el;
   final boolean hasTrue = fix != null;
   final double rawTrue = (trueAz() - offset + 360) % 360;
   new AlertDialog.Builder(this).setTitle("Tools").setItems(new String[]{"Target","Clearance","Distance","Calibrate azimuth"}, (d,i) -> {
     if (i == 0) targetDialog();
     else if (i == 1) clearance();
     else if (i == 2) distanceTool(sight,ready);
     else calibrate(rawTrue, ready && hasTrue && Math.abs(sight)<89);
   }).show();
 }
 void setOffset(float value) {
   offset = value;
   getPreferences(MODE_PRIVATE).edit().putFloat("headingOffset",value).apply();
   hud.invalidate();
 }
 void calibrate(double raw, boolean usable) {
   LinearLayout form = fields();
   TextView note = new TextView(this);
   note.setText(usable ? "Sight frozen when Tools was tapped: " + fmt(raw) + "° true before calibration. Enter the known true bearing of that sight." : "A GPS fix and a nonvertical sight are required. Aim at a known landmark and tap Tools again.");
   form.addView(note);
   EditText known = field(form,"Known true bearing (degrees)","");
   AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("Calibrate azimuth").setView(form)
       .setNeutralButton("Reset",(d,w)->setOffset(0)).setNegativeButton("Cancel",null);
   if (usable) dialog.setPositiveButton("Apply",(d,w)->{
     try {
       double bearing = Double.parseDouble(known.getText().toString());
       if (!Double.isFinite(bearing) || bearing < 0 || bearing >= 360) throw new NumberFormatException();
       setOffset((float)((bearing - raw + 540) % 360 - 180));
       toast("Azimuth correction: " + fmt(offset) + "°");
     } catch (NumberFormatException ex) { toast("Enter a bearing from 0 to under 360 degrees"); }
   });
   dialog.show();
 }
 void distanceTool(float sight, boolean ready) {
   LinearLayout form = fields();
   TextView instructions = new TextView(this);
   boolean haveBase = Double.isFinite(horizontalRange);
   instructions.setText("Frozen elevation: " + fmt(sight) + "°\n" + (haveBase
       ? "Use this sight if it is directly above the same base. Tap Measure to read the slant range, or start a new measurement."
       : "Aim the crosshair at the tree base. Enter the vertical distance in feet from the camera lens down to the base. On level ground, use lens height above ground. Keep the phone in the same position for both readings."));
   form.addView(instructions);
   EditText height = haveBase ? null : field(form, "Lens height above base (ft)", Double.toString(cameraHeight));
   AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("Obstacle distance").setView(form)
       .setNegativeButton("Cancel", (d, w) -> horizontalRange = Double.NaN);
   if (haveBase) dialog.setNeutralButton("Start over", (d,w) -> { horizontalRange = Double.NaN; toast("Aim at the base and tap Tools"); });
   dialog.setPositiveButton(haveBase ? "Measure" : "Sight base", (d,w) -> {
     if (!ready) { toast("Waiting for an elevation reading"); return; }
     double angle = Math.toRadians(sight);
     if (!haveBase) {
       double h;
       try { h = Double.parseDouble(height.getText().toString()); }
       catch (NumberFormatException ex) { toast("Enter lens height in feet"); return; }
       if (!Double.isFinite(h) || h <= 0) { toast("Enter a positive lens height"); return; }
       if (sight >= -1 || sight <= -89) { toast("Aim down at the base. This angle is too steep or too shallow for an estimate."); return; }
       cameraHeight = h;
       horizontalRange = h / Math.tan(-angle);
       new AlertDialog.Builder(this).setTitle("Estimated distance to base")
           .setMessage("Horizontal: " + fmt(horizontalRange) + " ft\nLine of sight to base: " + fmt(Math.hypot(horizontalRange, h)) + " ft\n\nFor another point on the same tree, aim directly above the base and tap Tools, then Distance again. Leaning trunks and overhanging branches can change the estimate.")
           .setPositiveButton("Aim at tree", null)
           .setNegativeButton("Finish", (a,b) -> horizontalRange = Double.NaN).show();
     } else {
       if (Math.abs(sight) >= 89) { toast("Sight a point below vertical"); return; }
       new AlertDialog.Builder(this).setTitle("Estimated obstacle distance")
           .setMessage("Line of sight to crosshair: " + fmt(horizontalRange / Math.cos(angle)) + " ft\nHorizontal: " + fmt(horizontalRange) + " ft")
           .setPositiveButton("Done", null).show();
       horizontalRange = Double.NaN;
     }
   }).show();
 }

 void capture(){if(capturing)return;if(camera==null){toast("Camera unavailable");return;} final double a=magneticAz();final float e=el,r=roll;final double t=trueAz();final boolean gps=fix!=null,valid=measured;final String coords=gps?coordinates(fix):"GPS unavailable";try{Camera.Parameters p=camera.getParameters();int angle = deviceAngle;
 if (angle == OrientationEventListener.ORIENTATION_UNKNOWN)
   angle = (360 - getWindowManager().getDefaultDisplay().getRotation() * 90) % 360;
 p.setRotation((sensorAngle + angle) % 360);camera.setParameters(p);capturing=true;camera.takePicture(null,null,(data,c)->{try{Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(data)),
   (decoder, info, source) -> {
     decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
     decoder.setMutableRequired(true);
   });Canvas cv=new Canvas(b);Paint paint=new Paint(3);paint.setColor(0xBB000000);cv.drawRect(0,0,b.getWidth(),b.getHeight()*.15f,paint);paint.setColor(Color.WHITE);paint.setTextSize(b.getWidth()/35f);cv.drawText(valid?direction(gps?t:a)+"  AZ M "+fmt(a)+(gps?" / T "+fmt(t):"")+"  EL "+fmt(e)+"  R "+fmt(r):"Sensor unavailable",20,b.getHeight()*.055f,paint);cv.drawText(coords,20,b.getHeight()*.11f,paint);float cx=b.getWidth()/2f,cy=b.getHeight()/2f;paint.setStrokeWidth(3);cv.drawLine(cx-50,cy,cx+50,cy,paint);cv.drawLine(cx,cy-50,cx,cy+50,paint);ContentValues values=new ContentValues();values.put(MediaStore.Images.Media.DISPLAY_NAME,"RF-survey-"+System.currentTimeMillis()+".jpg");values.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");values.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/RFTheodolite");android.net.Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);try(java.io.OutputStream out=getContentResolver().openOutputStream(uri)){b.compress(Bitmap.CompressFormat.JPEG,95,out);}toast("Saved to Pictures/RFTheodolite");}catch(Exception ex){toast("Capture save failed");}finally{if(camera==c)capturing=false;try{c.startPreview();}catch(Exception ignored){}}});}catch(Exception ex){capturing=false;toast("Capture failed");}}
 class HUD extends View{Paint p=new Paint(3);HUD(){super(MainActivity.this);}void text(Canvas c,String s,float x,float y,float size){p.setColor(Color.WHITE);p.setTextSize(size);p.setShadowLayer(4,1,1,Color.BLACK);c.drawText(s,x,y,p);p.clearShadowLayer();}protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),x=w/2,y=h/2,u=getResources().getDisplayMetrics().density;p.setColor(0xAA000000);c.drawRect(0,24*u,w,155*u,p);text(c,measured?direction(trueAz())+"   AZ "+fmt(magneticAz())+"° M"+(fix!=null?"  /  "+fmt(trueAz())+"° T":""):status,12*u,52*u,19*u);text(c,measured?"EL "+fmt(el)+"°    ROLL "+fmt(roll)+"°":"",12*u,78*u,19*u);text(c,fix==null?"Waiting for GPS / true north":coordinates(fix)+String.format(Locale.US,"  ±%.0f m",fix.getAccuracy()),12*u,103*u,13*u);text(c,(offset==0?"":"Cal "+fmt(offset)+"°   ")+"Sensor accuracy: "+(accuracy==3?"High":accuracy==2?"Medium":accuracy==1?"Low":"Unknown / calibrate"),12*u,126*u,13*u);if(fix!=null&&fix.hasAltitude())text(c,"GPS altitude: "+fmt(fix.getAltitude())+" m (ellipsoid)",12*u,145*u,12*u);p.setColor(0x557FFFFF);p.setStrokeWidth(u);for(int i=-2;i<=2;i++){c.drawLine(x+i*w/6,y-h/4,x+i*w/6,y+h/4,p);c.drawLine(x-w/3,y+i*h/10,x+w/3,y+i*h/10,p);}p.setColor(Color.CYAN);p.setStrokeWidth(2*u);c.drawLine(x-40*u,y,x+40*u,y,p);c.drawLine(x,y-40*u,x,y+40*u,p);if(target){double da=(targetAz-trueAz()+540)%360-180,de=targetEl-el;text(c,"TARGET "+fmt(targetAz)+"° T / "+fmt(targetEl)+"°",12*u,h-145*u,16*u);text(c,fix==null||!measured?"Waiting for true heading":(da>=0?"Right ":"Left ")+fmt(Math.abs(da))+"°   "+(de>=0?"Up ":"Down ")+fmt(Math.abs(de))+"°",12*u,h-120*u,16*u);}}}
}
