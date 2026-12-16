package dev.koth.engine.utils;

import java.util.List;

public final class KothengineWarm {
   public final float boundsMinZ;
   public final float scaleAmount;
   public final int[] kothengineWarmTable;
   public final float kothengineWarmAmount;
   public final int partIndex;
   public final float boundsMaxY;
   public final int[] kothengineValues;
   public final float[] personCustomTable;
   public final String kothengineWarmText;
   public final String[] kothengineWarmTexts;
   public final float boundsMaxX;
   public final int kothengineValue;
   public final int kothengineTextureValue;
   public final int kothengineWarmValue;
   public final int listSize;
   public final float[][] vectorEmitFloats;
   public final int personCustomValue;
   public final float boundsMaxZ;

   public boolean canFlag(int kothengineWarmValue, int vectorEmitValue) {
      int kothengineWarmValue2 = kothengineWarmValue;

      while (kothengineWarmValue2 >= 0) {
         if (kothengineWarmValue2 == vectorEmitValue) {
            return true;
         }

         kothengineWarmValue2 = this.kothengineWarmTable[kothengineWarmValue2];
      }

      return false;
   }

   private static AmountLoft getAmount(float[] kothengineWarmValues, int index, AmountLoft amountLoft) {
      amountLoft.matrixM0F = kothengineWarmValues[index];
      amountLoft.matrixMFloat = kothengineWarmValues[index + 1];
      amountLoft.matrixM02 = kothengineWarmValues[index + 2];
      amountLoft.translateX = kothengineWarmValues[index + 3];
      amountLoft.matrixM10 = kothengineWarmValues[index + 4];
      amountLoft.matrixM11 = kothengineWarmValues[index + 5];
      amountLoft.matrixM12 = kothengineWarmValues[index + 6];
      amountLoft.translateY = kothengineWarmValues[index + 7];
      amountLoft.matrixM20 = kothengineWarmValues[index + 8];
      amountLoft.loftAmount = kothengineWarmValues[index + 9];
      amountLoft.matrixM22 = kothengineWarmValues[index + 10];
      amountLoft.translateZ = kothengineWarmValues[index + 11];
      return amountLoft;
   }

   public float getMax() {
      if (this.personCustomValue < 0) {
         return 0.0F;
      } else {
         float kothengineWarmValue = this.personCustomTable[3 * this.personCustomValue + 1];
         float kothengineWarmBound = 0.0F;

         for (int i = 0; i < this.listSize; i++) {
            if (this.canFlag(i, this.personCustomValue)) {
               float[] kothengineWarmValues = this.vectorEmitFloats[i];

               for (int j = 0; j < kothengineWarmValues.length; j += 9) {
                  kothengineWarmBound = Math.max(kothengineWarmBound, kothengineWarmValue - kothengineWarmValues[j + 1]);
               }
            }
         }

         return kothengineWarmBound;
      }
   }

   public void handleAmounts(ForeShinScale foreShinScale, float[] kothengineWarmValues) {
      AmountLoft amountLoft = new AmountLoft();
      AmountLoft amountLoft2 = new AmountLoft();

      for (int i = 0; i < this.listSize; i++) {
         float kothengineWarmValue = this.personCustomTable[3 * i];
         float kothengineWarmValue2 = this.personCustomTable[3 * i + 1];
         float kothengineWarmValue3 = this.personCustomTable[3 * i + 2];
         amountLoft2.getAmount()
            .getAmountTranslateX(
               kothengineWarmValue + foreShinScale.offsetX[i],
               kothengineWarmValue2 + foreShinScale.foreShinTable[i],
               kothengineWarmValue3 + foreShinScale.offsetZ[i]
            )
            .getAmount3(foreShinScale.table[i])
            .getAmount(foreShinScale.rotationZ[i])
            .getAmountForFloat(foreShinScale.rotationX[i])
            .getAmountAmountLoft(foreShinScale.scaleX[i], foreShinScale.scaleY[i], foreShinScale.scaleZ[i])
            .getAmountTranslateX(-kothengineWarmValue, -kothengineWarmValue2, -kothengineWarmValue3);
         int kothengineWarmValue4 = this.kothengineWarmTable[i];
         if (kothengineWarmValue4 < 0) {
            amountLoft.getAmount(amountLoft2);
         } else {
            getAmount(kothengineWarmValues, kothengineWarmValue4 * 21, amountLoft).getAmountForAmountLoft(amountLoft2);
         }

         amountLoft.handleAmount(kothengineWarmValues, i * 21);
         amountLoft.handleAmountForFloatArrayInt(kothengineWarmValues, i * 21 + 12);
      }
   }

   public int getTexts(String kothengineWarmText) {
      for (int i = 0; i < this.listSize; i++) {
         if (this.kothengineWarmTexts[i].equals(kothengineWarmText)) {
            return i;
         }
      }

      return -1;
   }

   KothengineWarm(String text, LoftLatheFlag loftLatheFlag, int[] kothengineWarmValues, List<ForeEar> list, ForeEar foreEar) {
      this.kothengineWarmText = text;
      this.kothengineValue = loftLatheFlag.atlasWidth;
      this.kothengineTextureValue = loftLatheFlag.atlasHeight;
      this.kothengineValues = kothengineWarmValues != null ? kothengineWarmValues : loftLatheFlag.loftLatheTable;
      this.kothengineWarmValue = loftLatheFlag.getMax();
      this.listSize = list.size();
      this.kothengineWarmTexts = new String[this.listSize];
      this.kothengineWarmTable = new int[this.listSize];
      this.personCustomTable = new float[3 * this.listSize];
      this.vectorEmitFloats = new float[this.listSize][];
      int value = 0;
      float amount = Float.MAX_VALUE;
      float wrapDegreesBound = Float.MAX_VALUE;
      float maxValue3 = Float.MAX_VALUE;
      float maxValue4 = -Float.MAX_VALUE;
      float pilotStatusBound = -Float.MAX_VALUE;
      float maxValue6 = -Float.MAX_VALUE;

      for (int i = 0; i < this.listSize; i++) {
         ForeEar atla = list.get(i);
         this.kothengineWarmTexts[i] = atla.foreEarText;
         this.kothengineWarmTable[i] = atla.foreEar == null ? -1 : atla.foreEar.boneIndex;
         if (this.kothengineWarmTable[i] >= i) {
            throw new IllegalStateException("bone " + atla.foreEarText + " declared before its parent");
         }

         this.personCustomTable[3 * i] = atla.offsetX;
         this.personCustomTable[3 * i + 1] = atla.foreEarAmount;
         this.personCustomTable[3 * i + 2] = atla.shinFootAmount;
         this.vectorEmitFloats[i] = atla.rootTransform.getCopyOf();
         value += atla.rootTransform.getValue();
         float[] kothengineWarmValues2 = this.vectorEmitFloats[i];

         for (int j = 0; j < kothengineWarmValues2.length; j += 9) {
            amount = Math.min(amount, kothengineWarmValues2[j]);
            maxValue4 = Math.max(maxValue4, kothengineWarmValues2[j]);
            wrapDegreesBound = Math.min(wrapDegreesBound, kothengineWarmValues2[j + 1]);
            pilotStatusBound = Math.max(pilotStatusBound, kothengineWarmValues2[j + 1]);
            maxValue3 = Math.min(maxValue3, kothengineWarmValues2[j + 2]);
            maxValue6 = Math.max(maxValue6, kothengineWarmValues2[j + 2]);
         }
      }

      this.partIndex = value;
      this.personCustomValue = foreEar == null ? -1 : foreEar.boneIndex;
      if (value == 0) {
         maxValue6 = 0.0F;
         pilotStatusBound = 0.0F;
         maxValue4 = 0.0F;
         maxValue3 = 0.0F;
         wrapDegreesBound = 0.0F;
         amount = 0.0F;
      }

      this.boundsMaxX = amount;
      this.kothengineWarmAmount = wrapDegreesBound;
      this.boundsMinZ = maxValue3;
      this.scaleAmount = maxValue4;
      this.boundsMaxY = pilotStatusBound;
      this.boundsMaxZ = maxValue6;
   }

   public ForeShinScale getListSize() {
      return new ForeShinScale(this.listSize);
   }

   public float[] getAmounts() {
      return new float[this.listSize * 21];
   }
}
