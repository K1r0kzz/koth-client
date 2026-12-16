package dev.koth.engine.utils.sus.automatic;

public record C0786(
   int IIIIililiIIl,
   int IIIIililiIIi,
   int IIIIililiIlI,
   int IIIIililiIll,
   int IIIIililiIli,
   int IIIIililiIiI,
   int IIIIililiIil,
   long IIIIililiIii,
   String IIIIilililII,
   boolean IIIIilililIl
) {
   public static final C0786 IIlIliiIllI = new C0786(0, 0, 0, 0, 0, 0, 6, 0L, "", false);

   public C0786(int fromY, int fromZ, int timeMs, int place, int toX, int fromX, int cause, long toZ, String toY) {
      this(fromY, fromZ, timeMs, place, toX, fromX, cause, toZ, toY, C0072.IIIl(cause));
   }

   public double IIi() {
      double var1 = this.IIIIililiIll - this.IIIIililiIIl;
      double var3 = this.IIIIililiIli - this.IIIIililiIIi;
      double var5 = this.IIIIililiIiI - this.IIIIililiIlI;
      return Math.sqrt(var1 * var1 + var3 * var3 + var5 * var5);
   }

   public boolean IIl() {
      return !this.III() && this.IIIIilililIl;
   }

   public boolean III() {
      return this.IIIIililiIii == 0L;
   }
}
