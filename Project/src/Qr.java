package io.nodi.browser;
import com.google.zxing.*;
import com.google.zxing.common.*;
import com.google.zxing.qrcode.*;
final class Qr {
 static int[] pixels(String url,int size)throws WriterException{
  BitMatrix bits=new QRCodeWriter().encode(url,BarcodeFormat.QR_CODE,size,size);
  if(bits.getWidth()!=size)throw new WriterException();
  int[] data=new int[size*size];
  for(int y=0;y<size;y++)for(int x=0;x<size;x++)data[y*size+x]=bits.get(x,y)?0xff101216:0xffffffff;
  return data;
 }
 static String read(int[] data,int width,int height)throws Exception{
  BinaryBitmap map=new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(width,height,data)));
  return new QRCodeReader().decode(map).getText();
 }
}
