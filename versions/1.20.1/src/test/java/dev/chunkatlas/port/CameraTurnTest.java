package dev.chunkatlas.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.chunkatlas.engine.WorldProjection;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.junit.jupiter.api.Test;

class CameraTurnTest {
   private static final class Turned extends Camera {
      Turned(float yaw, float pitch) {
         this.setRotation(yaw, pitch);
      }
   }

   @Test
   void aSpotStaysWhereItIsWhileTheCameraTurns() {
      double[] eye = {100.0, 70.0, -40.0};
      for (float yaw = -180.0F; yaw <= 180.0F; yaw += 30.0F) {
         for (float pitch = -60.0F; pitch <= 60.0F; pitch += 20.0F) {
            Quaternionf q = Game.turn(new Turned(yaw, pitch));
            Matrix4f matrix = new Matrix4f().perspective((float)Math.toRadians(70.0), 16.0F / 9.0F, 0.05F, 1000.0F).rotate(q.conjugate(new Quaternionf()));
            double[] clip = new double[16];
            float[] cells = matrix.get(new float[16]);
            for (int i = 0; i < 16; i++) {
               clip[i] = cells[i];
            }

            Vec3 look = Vec3.directionFromRotation(pitch, yaw);
            float[] at = WorldProjection.project(spot(eye, look, 20.0), eye, clip, 1600, 900);
            assertNotNull(at, yaw + " " + pitch);
            assertEquals(800.0F, at[0], 0.5F);
            assertEquals(450.0F, at[1], 0.5F);
            assertNull(WorldProjection.project(spot(eye, look, -20.0), eye, clip, 1600, 900));
            float[] left = WorldProjection.project(spot(eye, Vec3.directionFromRotation(pitch, yaw - 10.0F), 20.0), eye, clip, 1600, 900);
            float[] above = WorldProjection.project(spot(eye, Vec3.directionFromRotation(pitch - 10.0F, yaw), 20.0), eye, clip, 1600, 900);
            assertEquals(true, left[0] < 790.0F, yaw + " " + pitch);
            assertEquals(true, above[1] < 440.0F, yaw + " " + pitch);
            float[] other = WorldProjection.project(spot(eye, look, 20.0), eye, new double[]{q.x, q.y, q.z, q.w}, 70.0, 1600, 900);
            assertEquals(800.0F, other[0], 0.5F);
         }
      }
   }

   private static double[] spot(double[] eye, Vec3 way, double far) {
      return new double[]{eye[0] + way.x * far, eye[1] + way.y * far, eye[2] + way.z * far};
   }
}
