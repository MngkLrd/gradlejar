package dev.minemods.traumacraft.health;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;

/** Authoritative player medical state. Saved to player attachment NBT on server. */
public final class BodyState {
    private final OrganState organs=new OrganState();
    public OrganState organs(){return organs;}
    public boolean hasAnyBleeding(){return hasBleeding()||organs.hasInternalBleeding();}
    public void impact(BodyPart part,float points,WoundKind kind){impact(part,points,kind,null);}
    public void impact(BodyPart part,float points,WoundKind kind,OrganState.Organ target){
        if(!Float.isFinite(points)||points<=0)return;
        float previous=health(part);
        wound(part,points,kind);
        if(organs.impact(part,points,kind,target))dirty=true;
        // A series of sub-threshold mechanical hits can still destroy the head.
        // Our anatomical model treats terminal mechanical head destruction as fatal brain trauma.
        if(part==BodyPart.HEAD&&previous>0&&health(part)<=0&&kind!=null&&kind!=WoundKind.BURN&&kind!=WoundKind.FROSTBITE){
            organs.destroyBrainByTrauma();dirty=true;
        }
    }
    public void physiologySecond(boolean breathing,boolean resting,float nutrition){physiologySecond(breathing,resting,nutrition,1);}
    public void physiologySecond(boolean breathing,boolean resting,float repair,float circulation){
        var before=organs.save();float loss=organs.second(bloodFraction(),breathing,resting&&!hasBleeding(),repair,circulation,pain()/100f);loseBlood(loss);
        if(!before.equals(organs.save()))dirty=true;
        woundSecond(resting,repair);
    }
    public boolean stabilizeInternal(BodyPart part){if(!organs.stabilize(part))return false;dirty=true;return true;}
    private final float[] health = new float[BodyPart.values().length];
    private final int[] contamination=new int[BodyPart.values().length], protection=new int[BodyPart.values().length];
    private static final int OPEN=WoundKind.CUT.bit|WoundKind.PUNCTURE.bit|WoundKind.LACERATION.bit|WoundKind.BURN.bit;
    public int contamination(BodyPart p){return contamination[p.ordinal()];}
    public boolean infected(BodyPart p){return contamination(p)>=60;}
    public boolean canRinse(BodyPart p){return health(p)>0&&bleeding(p)<2&&(wounds(p)&OPEN)!=0&&contamination(p)>20&&!infected(p);}
    public boolean rinse(BodyPart p){if(!canRinse(p))return false;contamination[p.ordinal()]=0;protection[p.ordinal()]=120;dirty=true;return true;}
    public boolean canDisinfect(BodyPart p){return health(p)>0&&bleeding(p)<2&&contamination(p)>0&&protection[p.ordinal()]<=0;}
    public boolean disinfect(BodyPart p){if(!canDisinfect(p))return false;protection[p.ordinal()]=120;dirty=true;return true;}
    private void woundSecond(boolean resting,float repair){
        for(var p:BodyPart.values()){
            int i=p.ordinal(),old=contamination[i],guard=protection[i];
            if(guard>0){protection[i]--;contamination[i]=Math.max(0,old-1);}
            else if(old>0&&health(p)>0&&(wounds(p)&OPEN)!=0){
                if(old<60&&bleeding(p)==0&&resting&&repair>=.75f)contamination[i]=Math.max(0,old-1);
                else contamination[i]=Math.min(100,old+1);
                if(contamination[i]>=60&&health(p)>1)damage(p,Math.min(.04f,health(p)-1));
            }else if(old>0)contamination[i]=Math.max(0,old-1);
            if(old!=contamination[i]||guard!=protection[i])dirty=true;
        }
    }
    private final byte[] wounds=new byte[BodyPart.values().length];
    private final byte[] bleeding = new byte[BodyPart.values().length];
    private final boolean[] fractured = new boolean[BodyPart.values().length];
    private final int[] boneRecovery = new int[BodyPart.values().length];
    public static final float MAX_BLOOD=5000f;
    private float bloodMl=MAX_BLOOD;
    private boolean dirty;
    private int concussionTicks;
    private int painkillerTicks;
    // Stored across relogs: no reset of the emergency treatment window by reconnecting.
    private int criticalGraceTicks;
    private boolean vitalityLinked; 
    public int concussionTicks() { return concussionTicks; }
    public int painkillerTicks() { return painkillerTicks; }

    /** Seconds are displayed in the UI; internal countdown is in server ticks. */
    public int criticalGraceTicks() { return criticalGraceTicks; }

    public float bloodMl(){return bloodMl;}
    public float bloodFraction(){return bloodMl/MAX_BLOOD;}
    public void loseBlood(float amount){
        if(!Float.isFinite(amount)||amount<=0)return;
        float next=Math.max(0,bloodMl-amount);
        if(next!=bloodMl){bloodMl=next;dirty=true;}
    }
    public void recoverBlood(float amount){
        if(hasAnyBleeding()||!Float.isFinite(amount)||amount<=0)return;
        float next=Math.min(MAX_BLOOD,bloodMl+amount);
        if(next!=bloodMl){bloodMl=next;dirty=true;}
    }
    public float pain(){
        float value=0;
        for(var part:BodyPart.values()){
            value+=(1-percent(part))*22f;
            if(fractured(part))value+=stabilized(part)?6f:16f;
            value+=bleeding(part)*4f;
        }
        if(concussionTicks>0)value+=12;
        return Math.min(100,value)*(painkillerTicks>0?.4f:1f);
    }
    public int shockStage(){
        float blood=bloodFraction(),pain=pain();
        int old=blood<=.4f?3:blood<=.6f||pain>=85?2:blood<=.85f||pain>=55?1:0;
        return Math.max(old,organs.systemicShock());
    }
    public boolean fatalBloodLoss(){return bloodFraction()<=.20f;}
    public boolean vitalDestroyed() {
        return health(BodyPart.HEAD) <= 0f || health(BodyPart.CHEST) <= 0f || organs.brainDestroyed();
    }

    /** Called once when bleeding, rather than an external hit, blacks a vital zone. */
    public void startCriticalGrace(int ticks) {
        if (criticalGraceTicks > 0 || !vitalDestroyed()) return;
        criticalGraceTicks = Math.max(1, ticks);
        dirty = true;
    }

    /** Returns true only once, when the final critical tick expires. */
    public boolean tickCriticalGrace() {
        if (criticalGraceTicks <= 0) return false;
        criticalGraceTicks--;
        dirty = true; // Persist the precise remaining grace on logout, including sub-second ticks.
        return criticalGraceTicks == 0;
    }
    public void addConcussion(int ticks) {
        concussionTicks = Math.max(concussionTicks, ticks);
        dirty = true;
    }
    public void setPainkillerTicks(int ticks) {
        painkillerTicks = Math.max(0, ticks);
        dirty = true;
    }
    /** Advance temporary screen effects in one-second increments. */
    public void tickMedicalEffects() {
        if (concussionTicks > 0) { concussionTicks = Math.max(0, concussionTicks - 20); dirty = true; }
        if (painkillerTicks > 0) { painkillerTicks = Math.max(0, painkillerTicks - 20); dirty = true; }
    }
    public boolean isVitalityLinked() { return vitalityLinked; }
    public void markVitalityLinked() { vitalityLinked = true; dirty = true; }

    public BodyState() { reset(); }

    public float health(BodyPart part) { return health[part.ordinal()]; }
    public int wounds(BodyPart part){return wounds[part.ordinal()]&WoundKind.ALL;}
    public void addWound(BodyPart part,WoundKind kind){
        int i=part.ordinal(),next=wounds(part)|kind.bit;
        if(next!=wounds(part)){wounds[i]=(byte)next;dirty=true;}
    }
    public void wound(BodyPart part,float points,WoundKind kind){
        if(!Float.isFinite(points)||points<=0)return;
        damage(part,points);
        addWound(part,kind);
        if(kind!=null&&(kind.bit&OPEN)!=0){int i=part.ordinal();contamination[i]=Math.min(100,Math.max(25,contamination[i]+15));protection[i]=0;dirty=true;}
    }
    public int bleeding(BodyPart part) { return bleeding[part.ordinal()]; }
    public boolean fractured(BodyPart part) { return fractured[part.ordinal()]; }
    public float percent(BodyPart part) { return health(part) / part.maximum; }

    /** Every two seconds: wound drains its own tissue; overflow from destroyed
     * tissue represents systemic blood loss, affecting every surviving zone.
     * Weak .35 / severe 1.2 local HP per step; systemic multiplier .5.
     */
    public float bleedStep() {
        float total=0,overflow=0,bloodLoss=0;
        for(BodyPart part:BodyPart.values()){
            int severity=bleeding(part);
            if(severity==0)continue;
            float loss=severity==2?1.2f:.35f;
            bloodLoss+=severity==2?65f:18f;
            float before=health(part);
            damage(part,loss);
            total+=loss;
            overflow+=Math.max(0,loss-before);
        }
        if(overflow>0)
            for(BodyPart part:BodyPart.values())
                if(health(part)>0)damage(part,overflow*.5f);
        loseBlood(bloodLoss);
        return total;
    }

    public boolean hasBleeding() {
        for (byte value : bleeding) if (value > 0) return true;
        return false;
    }
    public boolean hasInjury() {
        if(organs.impaired())return true;
        for (BodyPart part : BodyPart.values()) {
            if (health(part) < part.maximum || bleeding(part) > 0 || fractured(part)) return true;
        }
        return false;
    }
    public boolean hasFracturedLeg() {
        return fractured(BodyPart.LEFT_LEG) || fractured(BodyPart.RIGHT_LEG);
    }
    public float limbFunction(BodyPart part){
        return PhysicalFunction.limb(percent(part),fractured(part),stabilized(part));
    }
    public float legPenalty() {
        float fracturePenalty = 0f;
        if (hasFracturedLeg()) {
            fracturePenalty = ((fractured(BodyPart.LEFT_LEG) && !stabilized(BodyPart.LEFT_LEG)) ||
                (fractured(BodyPart.RIGHT_LEG) && !stabilized(BodyPart.RIGHT_LEG))) ? .42f : .22f;
        }
        float leg = Math.min(percent(BodyPart.LEFT_LEG), percent(BodyPart.RIGHT_LEG));
        float function=(limbFunction(BodyPart.LEFT_LEG)+limbFunction(BodyPart.RIGHT_LEG))/2f;
        return Math.max(Math.max(fracturePenalty,(1-function)*.60f), leg < 0.20f ? 0.32f : leg < 0.50f ? 0.16f : 0f);
    }
    public void damage(BodyPart part, float value) {
        if (!Float.isFinite(value) || value <= 0) return;
        int i = part.ordinal();
        health[i] = Math.max(0, health[i] - value);
        dirty = true;
    }
    public void setBleeding(BodyPart part, int severity) {
        int i = part.ordinal();
        byte updated = (byte) Math.min(2, Math.max(bleeding[i], severity));
        if (bleeding[i] != updated) { bleeding[i] = updated; dirty = true; }
    }
    public void reduceBleeding(BodyPart part){
        if(bleeding(part)==2){bleeding[part.ordinal()]=1;dirty=true;}
        else if(bleeding(part)==1)stopBleeding(part);
    }
    public void stopBleeding(BodyPart part) {
        bleeding[part.ordinal()] = 0;
        if(health(part)>=part.maximum&&!fractured(part))wounds[part.ordinal()]=0;
        dirty = true;
    }
    public void setFractured(BodyPart part, boolean value) {
        fractured[part.ordinal()] = value;
        boneRecovery[part.ordinal()] = 0;
        dirty = true;
    }
    public boolean stabilized(BodyPart part) { return fractured(part) && boneRecovery[part.ordinal()] > 0; }
    public boolean stabilize(BodyPart part, int recoveryTicks) {
        if (!fractured(part) || stabilized(part)) return false;
        boneRecovery[part.ordinal()] = Math.max(20, recoveryTicks);
        dirty = true;
        return true;
    }
    public boolean armImpaired() {
        return fractured(BodyPart.LEFT_ARM) || fractured(BodyPart.RIGHT_ARM)
            || percent(BodyPart.LEFT_ARM) < .70f || percent(BodyPart.RIGHT_ARM) < .70f;
    }
    public void recoverBones(int ticks) {
        if (ticks <= 0) return;
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            if (boneRecovery[i] > 0 && fractured[i]) {
                boneRecovery[i] = Math.max(0, boneRecovery[i] - ticks);
                if (boneRecovery[i] == 0) {fractured[i] = false;if(health(part)>=part.maximum&&bleeding(part)==0)wounds[i]=0;}
                dirty = true;
            }
        }
    }
    public boolean heal(BodyPart part, float amount) {
        if (!Float.isFinite(amount) || amount <= 0 || health(part) >= part.maximum) return false;
        int i = part.ordinal();
        health[i] = Math.min(part.maximum, health[i] + amount);
        if(health[i]>=part.maximum&&bleeding(part)==0&&!fractured(part))wounds[i]=0;
        if (!vitalDestroyed() && criticalGraceTicks > 0) criticalGraceTicks = 0;
        dirty = true;
        return true;
    }
    public BodyPart mostDamaged() {
        BodyPart target = null;
        float lowest = 1.0f;
        for (BodyPart part : BodyPart.values()) {
            if (percent(part) < lowest) { target = part; lowest = percent(part); }
        }
        return target;
    }
    public boolean healMostDamaged(float amount) {
        BodyPart target = null;
        float worst = 1.0f;
        for (BodyPart part : BodyPart.values()) {
            float fraction = percent(part);
            if (fraction > 0 && fraction < worst) { target = part; worst = fraction; }
        }
        if (target == null) return false;
        return heal(target, amount);
    }
    public BodyPart mostBleeding() {
        BodyPart found = null;
        int max = 0;
        for (BodyPart part : BodyPart.values()) {
            if (bleeding(part) > max) { max = bleeding(part); found = part; }
        }
        return found;
    }
    public BodyPart firstFracture() {
        for (BodyPart part : BodyPart.values()) if (fractured(part) && !stabilized(part)) return part;
        return null;
    }
    public void reset() {
        organs.reset();
        bloodMl=MAX_BLOOD;
        vitalityLinked = false;
        concussionTicks = 0;
        painkillerTicks = 0;
        criticalGraceTicks = 0;
        for (BodyPart part : BodyPart.values()) {
            int i = part.ordinal();
            health[i] = part.maximum;
            wounds[i]=0;
            contamination[i]=0;protection[i]=0;
            bleeding[i] = 0;
            fractured[i] = false;
            boneRecovery[i] = 0;
        }
        dirty = true;
    }
    public boolean takeDirty() {
        boolean result = dirty;
        dirty = false;
        return result;
    }
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag result = new CompoundTag();
        result.putFloat("bloodMl",bloodMl);
        result.put("organs_v1",organs.save());
        result.putBoolean("vitalityLinked", vitalityLinked);
        result.putInt("concussionTicks", concussionTicks);
        result.putInt("painkillerTicks", painkillerTicks);
        result.putInt("criticalGraceTicks", criticalGraceTicks);
        for (BodyPart part : BodyPart.values()) {
            CompoundTag zone = new CompoundTag();
            zone.putFloat("hp", health(part));
            zone.putByte("wounds",wounds[part.ordinal()]);
            zone.putInt("contamination",contamination[part.ordinal()]);zone.putInt("woundProtection",protection[part.ordinal()]);
            zone.putByte("bleed", bleeding[part.ordinal()]);
            zone.putBoolean("fracture", fractured(part));
            zone.putInt("boneRecovery", boneRecovery[part.ordinal()]);
            result.put(part.name(), zone);
        }
        return result;
    }
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt) {
        reset();
        if(nbt.contains("organs_v1",10))organs.load(nbt.getCompound("organs_v1"));
        float storedBlood=nbt.contains("bloodMl",99)?nbt.getFloat("bloodMl"):MAX_BLOOD;
        bloodMl=Float.isFinite(storedBlood)?Math.max(0,Math.min(MAX_BLOOD,storedBlood)):MAX_BLOOD;
        vitalityLinked = nbt.getBoolean("vitalityLinked");
        concussionTicks = Math.max(0, nbt.getInt("concussionTicks"));
        painkillerTicks = Math.max(0, nbt.getInt("painkillerTicks"));
        criticalGraceTicks = Math.max(0, nbt.getInt("criticalGraceTicks"));
        for (BodyPart part : BodyPart.values()) {
            if (!nbt.contains(part.name(), 10)) continue;
            CompoundTag zone = nbt.getCompound(part.name());
            int i = part.ordinal();
            float stored = zone.contains("hp", 99) ? zone.getFloat("hp") : part.maximum;
            health[i] = Float.isFinite(stored) ? Math.max(0, Math.min(part.maximum, stored)) : part.maximum;
            wounds[i]=(byte)(zone.getByte("wounds")&WoundKind.ALL);
            contamination[i]=Math.max(0,Math.min(100,zone.getInt("contamination")));protection[i]=Math.max(0,Math.min(120,zone.getInt("woundProtection")));
            bleeding[i] = (byte) Math.max(0, Math.min(2, zone.getByte("bleed")));
            fractured[i] = zone.getBoolean("fracture");
            boneRecovery[i] = fractured[i] ? Math.max(0, Math.min(12000, zone.getInt("boneRecovery"))) : 0;
        }
        dirty = true;
    }
}
