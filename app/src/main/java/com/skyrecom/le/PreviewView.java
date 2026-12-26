package com.skyrecom.le;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * 3D preview of the morphed mesh, like the desktop BodySlide preview.
 * Geometry comes from the native core (previewMesh, BSPV blob): the exact
 * vertices a Build would write, rendered untextured with flat colors —
 * skin tone for body shapes, muted palette for outfit pieces.
 * Drag to orbit, pinch to zoom.
 */
public class PreviewView extends GLSurfaceView {
  static class Shape {
    String name;
    FloatBuffer pos, normal;
    ShortBuffer index;
    int indexCount;
    float[] color;
  }

  public static class Parsed {
    public final List<Shape> shapes = new ArrayList<>();
    public int tris;
    public String error;
    float[] center = {0, 0, 0};
    float radius = 1f;
  }

  private static final float[][] PALETTE = {
      {0.72f, 0.55f, 0.25f}, {0.45f, 0.16f, 0.20f}, {0.30f, 0.38f, 0.48f},
      {0.20f, 0.45f, 0.42f}, {0.42f, 0.30f, 0.52f}, {0.55f, 0.35f, 0.22f},
      {0.35f, 0.35f, 0.38f}, {0.62f, 0.25f, 0.35f}};
  private static final float[] SKIN = {0.87f, 0.66f, 0.54f};

  private final Renderer renderer = new Renderer();
  private final ScaleGestureDetector scaleDetector;
  private float lastX, lastY;
  volatile float yaw = 0f, pitch = 0f, zoom = 1f;

  public PreviewView(Context ctx) {
    super(ctx);
    setEGLContextClientVersion(2);
    setRenderer(renderer);
    setRenderMode(RENDERMODE_WHEN_DIRTY);
    scaleDetector = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
      @Override public boolean onScale(ScaleGestureDetector d) {
        zoom = Math.max(0.35f, Math.min(4f, zoom * d.getScaleFactor()));
        requestRender();
        return true;
      }
    });
  }

  public void setMesh(final Parsed p) {
    queueEvent(() -> {
      renderer.shapes = p.shapes;
      renderer.center = p.center;
      renderer.radius = p.radius;
      requestRender();
    });
  }

  public void resetView() { yaw = 0f; pitch = 0f; zoom = 1f; requestRender(); }
  public void sideView() { yaw = 90f; pitch = 0f; requestRender(); }

  @Override public boolean onTouchEvent(MotionEvent e) {
    scaleDetector.onTouchEvent(e);
    if (e.getPointerCount() == 1) {
      if (e.getAction() == MotionEvent.ACTION_DOWN) {
        lastX = e.getX(); lastY = e.getY();
      } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
        yaw += (e.getX() - lastX) * 0.45f;
        pitch = Math.max(-80f, Math.min(80f, pitch + (e.getY() - lastY) * 0.45f));
        lastX = e.getX(); lastY = e.getY();
        requestRender();
      }
    }
    return true;
  }

  /** Parses the native BSPV/BSPE blob. Runs off the GL thread. */
  public static Parsed parse(byte[] blob) {
    Parsed p = new Parsed();
    if (blob == null || blob.length < 6) { p.error = "preview vazio"; return p; }
    ByteBuffer b = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN);
    String magic = new String(blob, 0, 4);
    if (magic.equals("BSPE")) {
      int len = b.getShort(4) & 0xFFFF;
      p.error = new String(blob, 6, Math.min(len, blob.length - 6));
      return p;
    }
    if (!magic.equals("BSPV")) { p.error = "preview: formato desconhecido"; return p; }
    int version = b.getInt(4);
    if (version != 1) { p.error = "preview: versão " + version; return p; }
    int shapeCount = b.getInt(8);
    b.position(12);
    float minX = 1e9f, minY = 1e9f, minZ = 1e9f, maxX = -1e9f, maxY = -1e9f, maxZ = -1e9f;
    int paletteIdx = 0;
    try {
      for (int s = 0; s < shapeCount; s++) {
        int nameLen = b.getShort() & 0xFFFF;
        byte[] nb = new byte[nameLen]; b.get(nb);
        String name = new String(nb, "UTF-8");
        int vc = b.getInt(), tc = b.getInt();
        float[] verts = new float[vc * 3];
        b.asFloatBuffer().get(verts); b.position(b.position() + vc * 12);
        float[] normals = new float[vc * 3];
        b.asFloatBuffer().get(normals); b.position(b.position() + vc * 12);
        short[] tris = new short[tc * 3];
        b.asShortBuffer().get(tris); b.position(b.position() + tc * 6);
        if (vc > 65535) continue; // GLES2 index limit; shape skipped
        for (int i = 0; i < vc; i++) {
          float x = verts[i * 3], y = verts[i * 3 + 1], z = verts[i * 3 + 2];
          if (x < minX) minX = x; if (x > maxX) maxX = x;
          if (y < minY) minY = y; if (y > maxY) maxY = y;
          if (z < minZ) minZ = z; if (z > maxZ) maxZ = z;
        }
        Shape sh = new Shape();
        sh.name = name;
        sh.pos = floatBuffer(verts);
        sh.normal = floatBuffer(normals);
        sh.index = shortBuffer(tris);
        sh.indexCount = tris.length;
        String ln = name.toLowerCase(Locale.US);
        boolean skin = ln.contains("body") || ln.contains("skin") || ln.contains("female")
            || ln.contains("hand") || ln.contains("feet") || ln.contains("foot")
            || ln.contains("head") || ln.contains("base");
        sh.color = skin ? SKIN : PALETTE[paletteIdx++ % PALETTE.length];
        p.shapes.add(sh);
        p.tris += tc;
      }
    } catch (Exception e) {
      p.error = "preview: " + e.getMessage();
      return p;
    }
    if (p.shapes.isEmpty()) { p.error = "preview: nenhuma shape"; return p; }
    p.center = new float[]{(minX + maxX) / 2f, (minY + maxY) / 2f, (minZ + maxZ) / 2f};
    float dx = maxX - minX, dy = maxY - minY, dz = maxZ - minZ;
    p.radius = Math.max(1f, (float) Math.sqrt(dx * dx + dy * dy + dz * dz) / 2f);
    return p;
  }

  private static FloatBuffer floatBuffer(float[] a) {
    FloatBuffer f = ByteBuffer.allocateDirect(a.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    f.put(a); f.position(0); return f;
  }
  private static ShortBuffer shortBuffer(short[] a) {
    ShortBuffer s = ByteBuffer.allocateDirect(a.length * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
    s.put(a); s.position(0); return s;
  }

  private class Renderer implements GLSurfaceView.Renderer {
    List<Shape> shapes = new ArrayList<>();
    float[] center = {0, 0, 0};
    float radius = 1f;
    int program, aPos, aNormal, uMvp, uModel, uColor;
    int width = 1, height = 1;

    private int shader(int type, String src) {
      int id = GLES20.glCreateShader(type);
      GLES20.glShaderSource(id, src);
      GLES20.glCompileShader(id);
      return id;
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig cfg) {
      String vs = "attribute vec3 aPos; attribute vec3 aNormal;"
          + "uniform mat4 uMvp; uniform mat4 uModel; varying vec3 vNormal;"
          + "void main(){ vNormal = mat3(uModel) * aNormal;"
          + " gl_Position = uMvp * vec4(aPos, 1.0); }";
      String fs = "precision mediump float; uniform vec3 uColor; varying vec3 vNormal;"
          + "void main(){ vec3 n = normalize(vNormal);"
          + " vec3 l = normalize(vec3(0.4, 0.6, 0.8));"
          + " float d = abs(dot(n, l));"
          + " float light = 0.38 + 0.72 * d;"
          + " gl_FragColor = vec4(uColor * light, 1.0); }";
      program = GLES20.glCreateProgram();
      GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, vs));
      GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, fs));
      GLES20.glLinkProgram(program);
      aPos = GLES20.glGetAttribLocation(program, "aPos");
      aNormal = GLES20.glGetAttribLocation(program, "aNormal");
      uMvp = GLES20.glGetUniformLocation(program, "uMvp");
      uModel = GLES20.glGetUniformLocation(program, "uModel");
      uColor = GLES20.glGetUniformLocation(program, "uColor");
      GLES20.glEnable(GLES20.GL_DEPTH_TEST);
      GLES20.glDisable(GLES20.GL_CULL_FACE);
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) {
      width = Math.max(1, w); height = Math.max(1, h);
      GLES20.glViewport(0, 0, width, height);
    }

    @Override public void onDrawFrame(GL10 gl) {
      GLES20.glClearColor(0.07f, 0.08f, 0.10f, 1f);
      GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
      if (shapes.isEmpty() || program == 0) return;
      float aspect = (float) width / height;
      float[] proj = new float[16], view = new float[16], model = new float[16];
      float[] mv = new float[16], mvp = new float[16], tmp = new float[16];
      float dist = radius * 2.6f / zoom;
      Matrix.perspectiveM(proj, 0, 42f, aspect, Math.max(0.1f, dist - radius * 2f), dist + radius * 4f);
      Matrix.setLookAtM(view, 0, 0, 0, dist, 0, 0, 0, 0, 1, 0);
      // Skyrim (x right, y front, z up) -> GL (x screen, y up, z toward camera),
      // character facing the camera: columns X=(-1,0,0) Y=(0,0,1) Z=(0,1,0).
      float[] basis = {-1,0,0,0, 0,0,1,0, 0,1,0,0, 0,0,0,1};
      Matrix.setIdentityM(model, 0);
      Matrix.rotateM(model, 0, pitch, 1, 0, 0);
      Matrix.rotateM(model, 0, yaw, 0, 1, 0);
      Matrix.multiplyMM(tmp, 0, model, 0, basis, 0);
      Matrix.translateM(tmp, 0, -center[0], -center[1], -center[2]);
      System.arraycopy(tmp, 0, model, 0, 16);
      Matrix.multiplyMM(mv, 0, view, 0, model, 0);
      Matrix.multiplyMM(mvp, 0, proj, 0, mv, 0);
      GLES20.glUseProgram(program);
      GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0);
      GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0);
      GLES20.glEnableVertexAttribArray(aPos);
      GLES20.glEnableVertexAttribArray(aNormal);
      for (Shape sh : shapes) {
        GLES20.glUniform3fv(uColor, 1, sh.color, 0);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, sh.pos);
        GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, 0, sh.normal);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, sh.indexCount, GLES20.GL_UNSIGNED_SHORT, sh.index);
      }
      GLES20.glDisableVertexAttribArray(aPos);
      GLES20.glDisableVertexAttribArray(aNormal);
    }
  }
}
