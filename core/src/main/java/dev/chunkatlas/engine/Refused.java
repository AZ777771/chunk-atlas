package dev.chunkatlas.engine;

public final class Refused extends Exception {
   private static final long serialVersionUID = 1L;
   private final transient Message why;

   public Refused(String key, Object... args) {
      this(Message.of(key, args));
   }

   public Refused(Message why) {
      super(why.toString());
      this.why = why;
   }

   public Message why() {
      return this.why;
   }
}
