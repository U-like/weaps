#include <jni.h>
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <cstring>

static bool extension(const char* list, const char* name) {
    if (!list) return false;
    const size_t n=std::strlen(name);
    for (const char* p=list;(p=std::strstr(p,name));p+=n)
        if ((p==list||p[-1]==' ')&&(p[n]==' '||p[n]=='\0')) return true;
    return false;
}
using NextFn=EGLBoolean (*)(EGLDisplay,EGLSurface,EGLuint64KHR*);
using QueryFn=EGLBoolean (*)(EGLDisplay,EGLSurface,EGLuint64KHR,EGLint,const EGLint*,EGLnsecsANDROID*);
using SupportedFn=EGLBoolean (*)(EGLDisplay,EGLSurface,EGLint);
static NextFn nextFrame=nullptr;
static QueryFn getFrame=nullptr;
extern "C" JNIEXPORT jint JNICALL Java_dev_mobfgsr_mobile_PresentProbe_enable(JNIEnv*,jclass){
    EGLDisplay d=eglGetCurrentDisplay();EGLSurface s=eglGetCurrentSurface(EGL_DRAW);
    if(d==EGL_NO_DISPLAY||s==EGL_NO_SURFACE)return 0;
    if(!extension(eglQueryString(d,EGL_EXTENSIONS),"EGL_ANDROID_get_frame_timestamps"))return 0;
    nextFrame=reinterpret_cast<NextFn>(eglGetProcAddress("eglGetNextFrameIdANDROID"));
    getFrame=reinterpret_cast<QueryFn>(eglGetProcAddress("eglGetFrameTimestampsANDROID"));
    auto supported=reinterpret_cast<SupportedFn>(eglGetProcAddress("eglGetFrameTimestampsSupportedANDROID"));
    if(!nextFrame||!getFrame||!supported)return 0;
    if(!eglSurfaceAttrib(d,s,EGL_TIMESTAMPS_ANDROID,EGL_TRUE)){eglGetError();return 0;}
    if(!supported(d,s,EGL_DISPLAY_PRESENT_TIME_ANDROID)){eglGetError();return 0;}
    return 1;
}
extern "C" JNIEXPORT jlong JNICALL Java_dev_mobfgsr_mobile_PresentProbe_nextId(JNIEnv*,jclass){
    EGLDisplay d=eglGetCurrentDisplay();EGLSurface s=eglGetCurrentSurface(EGL_DRAW);EGLuint64KHR id=0;
    if(!nextFrame||d==EGL_NO_DISPLAY||s==EGL_NO_SURFACE||!nextFrame(d,s,&id)){eglGetError();return -3;}
    return static_cast<jlong>(id);
}
extern "C" JNIEXPORT jlong JNICALL Java_dev_mobfgsr_mobile_PresentProbe_presentTime(JNIEnv*,jclass,jlong id){
    EGLDisplay d=eglGetCurrentDisplay();EGLSurface s=eglGetCurrentSurface(EGL_DRAW);EGLint key=EGL_DISPLAY_PRESENT_TIME_ANDROID;EGLnsecsANDROID value=-2;
    if(!getFrame||d==EGL_NO_DISPLAY||s==EGL_NO_SURFACE||!getFrame(d,s,static_cast<EGLuint64KHR>(id),1,&key,&value)){eglGetError();return -3;}
    return static_cast<jlong>(value);
}
