package dev.chunkatlas.port;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

public final class CardClock {
   private int query;
   private boolean runs;
   private boolean waits;

   public boolean start() {
      if (this.waits || GL15.glGetQueryi(GL33.GL_TIME_ELAPSED, GL15.GL_CURRENT_QUERY) != 0) {
         return false;
      }

      if (this.query == 0) {
         this.query = GL15.glGenQueries();
      }

      GL15.glBeginQuery(GL33.GL_TIME_ELAPSED, this.query);
      this.runs = true;
      return true;
   }

   public void stop() {
      if (this.runs) {
         GL15.glEndQuery(GL33.GL_TIME_ELAPSED);
         this.runs = false;
         this.waits = true;
      }
   }

   public long took() {
      if (!this.waits || GL15.glGetQueryObjecti(this.query, GL15.GL_QUERY_RESULT_AVAILABLE) == 0) {
         return 0L;
      }

      this.waits = false;
      return GL33.glGetQueryObjecti64(this.query, GL15.GL_QUERY_RESULT);
   }
}
