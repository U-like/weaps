package dev.mobfgsr.mobile;
import android.opengl.GLES30;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.Locale;
/** Deterministic producer readback, outside timed section. Full RGBA hashes plus RGB samples. */
final class ImageValidation {
    static final int FRAMES=12,STEP=97;
    final String[] hashes=new String[FRAMES];final byte[][] samples=new byte[FRAMES][];
    ByteBuffer buffer;final int pixels;
    ImageValidation(int w,int h){pixels=w*h;buffer=ByteBuffer.allocateDirect(pixels*4);}
    void capture(int frame,MainActivity.Lab.Target t)throws Exception{
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER,t.f);GLES30.glReadBuffer(GLES30.GL_COLOR_ATTACHMENT0);
        buffer.clear();GLES30.glReadPixels(0,0,t.w,t.h,GLES30.GL_RGBA,GLES30.GL_UNSIGNED_BYTE,buffer);buffer.position(0);buffer.limit(pixels*4);
        MessageDigest md=MessageDigest.getInstance("SHA-256");md.update(buffer);StringBuilder h=new StringBuilder();for(byte b:md.digest())h.append(String.format(Locale.US,"%02x",b&255));hashes[frame]=h.toString();
        byte[] rgb=new byte[((pixels+STEP-1)/STEP)*3];int k=0;
        for(int p=0;p<pixels;p+=STEP){int i=p*4;rgb[k++]=buffer.get(i);rgb[k++]=buffer.get(i+1);rgb[k++]=buffer.get(i+2);}samples[frame]=rgb;
    }
    void releaseBuffer(){buffer=null;}
    static String compare(ImageValidation a,ImageValidation b){
        if(a==null||b==null)return "Validation unavailable";
        int equal=0,max=0;long count=0,different=0;double sum=0,worst=0;
        for(int i=0;i<FRAMES;i++){
            if(a.hashes[i]==null||b.hashes[i]==null)return "Validation incomplete";
            if(a.hashes[i].equals(b.hashes[i]))equal++;
            double frame=0;for(int j=0;j<a.samples[i].length;j++){int d=Math.abs((a.samples[i][j]&255)-(b.samples[i][j]&255));max=Math.max(max,d);if(d!=0)different++;sum+=d*d;frame+=d*d;count++;}
            worst=Math.max(worst,frame/a.samples[i].length);
        }
        return String.format(Locale.US,"Full RGBA SHA256 exact %d/%d | sampled RGB differing %.5f%% | sampled PSNR %s dB | worst frame %s dB | sampled max delta %d/255",equal,FRAMES,different*100.0/count,psnr(sum/count),psnr(worst),max);
    }
    static String psnr(double mse){return mse==0?"inf":String.format(Locale.US,"%.3f",10*Math.log10(65025/mse));}
    static boolean exact(ImageValidation a,ImageValidation b){if(a==null||b==null)return false;for(int i=0;i<FRAMES;i++)if(a.hashes[i]==null||!a.hashes[i].equals(b.hashes[i]))return false;return true;}
}
