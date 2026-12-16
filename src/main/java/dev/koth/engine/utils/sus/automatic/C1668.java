package dev.koth.engine.utils.sus.automatic;

final class C1668 {
   int IIillIlIlll;
   int IIillIlIlli;
   int IIillIlIiIl;
   int IIillIlIlii;
   boolean IIillIlIill;
   int IIillIlIlil;
   boolean IIillIlIilI;
   int IIillIlIiII;
   int IIillIlIliI;
   long IIillIlIiIi;

   boolean IIl(int z0, int x1, int x0, int z1, int y0, int y1) {
      return this.IIillIlIlll <= z0
         && this.IIillIlIlil >= z1
         && this.IIillIlIlli <= x1
         && this.IIillIlIlii >= y0
         && this.IIillIlIliI <= x0
         && this.IIillIlIiII >= y1;
   }

   boolean III(int y0, int y1, int z0, int x1, int z1, int x0) {
      return this.IIillIlIlll <= x1
         && this.IIillIlIlil >= y0
         && this.IIillIlIlli <= z1
         && this.IIillIlIlii >= y1
         && this.IIillIlIliI <= x0
         && this.IIillIlIiII >= z0;
   }

   C1668(int minZ, int kind, int maxZ, int minX, int maxY, int maxX, int ms, long minY) {
      this.IIillIlIlll = minZ;
      this.IIillIlIlli = kind;
      this.IIillIlIliI = maxZ;
      this.IIillIlIlil = minX;
      this.IIillIlIlii = maxY;
      this.IIillIlIiII = maxX;
      this.IIillIlIiIl = ms;
      this.IIillIlIiIi = minY;
   }
}
