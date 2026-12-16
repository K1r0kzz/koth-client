package dev.koth.combatengine.client.settings;

import dev.koth.combatengine.client.settings.range.NamedRange;
import dev.koth.combatengine.client.settings.range.RangeBand;
import dev.koth.combatengine.client.settings.range.RangeBounds;
import dev.koth.combatengine.client.utils.strings.Concat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class NamedRangeGroupSetting extends Setting {
   private final List<NamedRange> ranges = new ArrayList<>();
   private final List<RangeBand> bands = new ArrayList<>();
   private RangeBounds bounds;

   public NamedRangeGroupSetting(CharSequence label, NamedRange... ranges) {
      super(label);
      Collections.addAll(this.ranges, ranges);
   }

   public NamedRangeGroupSetting bounds(CharSequence label, float minimum, float maximum, float step, CharSequence unit) {
      this.bounds = new RangeBounds(label, minimum, maximum, step, unit);

      for (NamedRange range : this.ranges) {
         range.constrain(range.getLower(), range.getUpper(), this.bounds);
      }

      return this;
   }

   public NamedRangeGroupSetting band(CharSequence label, float lower, float upper) {
      this.bands.add(new RangeBand(label, lower, upper));
      return this;
   }

   public boolean hasBounds() {
      return this.bounds != null;
   }

   public List<RangeBand> getBands() {
      return Collections.unmodifiableList(this.bands);
   }

   public List<NamedRange> getRanges() {
      return Collections.unmodifiableList(this.ranges);
   }

   private static boolean sameRangeLabel(CharSequence first, CharSequence second) {
      return Concat.contentEquals(first, second);
   }

   public NamedRange findRange(CharSequence label) {
      for (NamedRange range : this.ranges) {
         if (sameRangeLabel(range.getLabel(), label)) {
            return range;
         }
      }

      return null;
   }

   public boolean isEnabled(CharSequence label) {
      NamedRange range = this.findRange(label);
      return range != null && range.isEnabled();
   }

   public boolean contains(NamedRange range, float value) {
      if (this.bounds == null) {
         return true;
      } else {
         return value < range.getLower() ? false : !(range.getUpper() < this.bounds.maximum()) || value < range.getUpper();
      }
   }

   public boolean coversAll(NamedRange range) {
      return this.bounds == null || range.getLower() <= this.bounds.minimum() && !(range.getUpper() < this.bounds.maximum());
   }

   public void moveRange(int from, int to) {
      if (from >= 0 && from < this.ranges.size()) {
         to = Math.max(0, Math.min(this.ranges.size() - 1, to));
         if (from != to) {
            this.ranges.add(to, this.ranges.remove(from));
            this.notifyChanged();
         }
      }
   }

   public void toggleRange(int index) {
      NamedRange range = this.ranges.get(index);
      range.setEnabled(!range.isEnabled());
      this.notifyChanged();
   }

   public void setRange(NamedRange range, float first, float second) {
      if (this.bounds != null) {
         range.constrain(first, second, this.bounds);
         this.notifyChanged();
      }
   }

   public RangeBounds getBounds() {
      return this.bounds;
   }

   @Override
   public String getTypeId() {
      return "pri";
   }
}
