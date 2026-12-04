package dev.chunkatlas.engine;

public final class WorldProjection {
   private static final double NEAR = 0.05;

   private WorldProjection() {
   }

   public static float[] project(double[] world, double[] camera, double[] rotation, double fov, int width, int height) {
      double dx = world[0] - camera[0];
      double dy = world[1] - camera[1];
      double dz = world[2] - camera[2];
      double ux = -rotation[0];
      double uy = -rotation[1];
      double uz = -rotation[2];
      double w = rotation[3];
      double tx = 2.0 * (uy * dz - uz * dy);
      double ty = 2.0 * (uz * dx - ux * dz);
      double tz = 2.0 * (ux * dy - uy * dx);
      double vx = dx + w * tx + (uy * tz - uz * ty);
      double vy = dy + w * ty + (uz * tx - ux * tz);
      double vz = dz + w * tz + (ux * ty - uy * tx);
      double depth = -vz;
      if (depth <= NEAR) {
         return null;
      }

      double tan = Math.tan(Math.toRadians(fov) / 2.0);
      double aspect = (double)width / height;
      double ndcX = vx / (depth * tan * aspect);
      double ndcY = vy / (depth * tan);
      return new float[]{(float)((ndcX * 0.5 + 0.5) * width), (float)((0.5 - ndcY * 0.5) * height)};
   }

   public static float[] project(double[] world, double[] camera, double[] clip, int width, int height) {
      double dx = world[0] - camera[0];
      double dy = world[1] - camera[1];
      double dz = world[2] - camera[2];
      double x = clip[0] * dx + clip[4] * dy + clip[8] * dz + clip[12];
      double y = clip[1] * dx + clip[5] * dy + clip[9] * dz + clip[13];
      double w = clip[3] * dx + clip[7] * dy + clip[11] * dz + clip[15];
      if (w <= NEAR) {
         return null;
      }

      return new float[]{(float)((x / w * 0.5 + 0.5) * width), (float)((0.5 - y / w * 0.5) * height)};
   }
}
