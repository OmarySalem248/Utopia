package game.engine.colonist;

import java.util.random.RandomGenerator;
import game.engine.buildings.EmployingBuilding;
import game.engine.colonist.effects.EffectsManager;
import game.engine.buildings.Dwelling;
import game.engine.colonist.career.ColonistCareer;
import game.engine.colonist.skills.SkillSet;
import game.engine.colonist.career.WorkSchedule;
import game.engine.colonist.career.job.Job;
import game.engine.colonist.personality.Personality;
import game.engine.colonist.personality.PersonalityFactory;
import game.engine.colonist.personality.PersonalityTraits;
import game.engine.economy.Payroll;
import game.engine.economy.Wallet;
import game.engine.colonist.career.profession.Profession;
import game.engine.colonist.career.profession.ProfessionRegistry;
import game.engine.Colony;
import game.engine.inventory.Inventory;
import game.engine.colonist.mood.Mood;
import game.engine.colonist.topics.TopicMemory;
import game.engine.colonist.topics.experience.Experience;
import game.engine.colonist.topics.experience.WorkExperience;
import game.engine.relationships.Relationship;
import game.engine.relationships.RelationshipSet;
import game.engine.relationships.RelationshipType;



import java.util.ArrayList;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class Colonist {
    private String name;


    private ColonistCareer career = new ColonistCareer();
    private volatile WorkSchedule schedule = WorkSchedule.none(); // reset by setProfession
    private int id;
    private int energy;
    private int baseProductivity;
    private EmployingBuilding assignedBuilding;
    private int age;
    private int ageMonths;
    private int hp;
    private Colonist bioFather;
    private Colonist bioMother;
    private ArrayList<Colonist> children;
    private String status;
    private volatile long interactingUntil = Long.MIN_VALUE; // game tick an ongoing interaction ends

    public boolean isInteractingAt(long tick)   { return tick < interactingUntil; }
    public void setInteractingUntil(long tick)  { this.interactingUntil = tick; }
    public long getInteractingUntil()           { return interactingUntil; }

    // ----- Social battery -----
    // Interactions drain it (from the initiator's thread, possibly not ours), being alone on a
    // tile recharges it, so access is synchronized.
    private static final int SOCIAL_BATTERY_BASE = 150;
    private int socialBattery;

    /** 150 + extroversion (traits run -100..100, so 50..250); clamped at 0 just in case. */
    public int getMaxSocialBattery() {
        return Math.max(0, SOCIAL_BATTERY_BASE + personality.getTrait(PersonalityTraits.EXTROVERSION));
    }
    public synchronized int getSocialBattery() { return socialBattery; }
    public synchronized void drainSocialBattery(int amount) {
        socialBattery = Math.max(0, socialBattery - amount);
    }
    public synchronized void rechargeSocialBattery(int amount) {
        socialBattery = Math.min(getMaxSocialBattery(), socialBattery + amount);
    }

    /** Spouse or family: the only people a Utopian will still interact with on an empty battery. */
    public boolean isCloseCompanion(Colonist other) {
        Relationship rel = relationships.get(other);
        boolean spouse = rel != null && rel.isMarriagestatus();
        return spouse || isRelated(other);
    }

    /** Whether this Utopian is up for an interaction with {@code other} right now. */
    public boolean canInteractWith(Colonist other) {
        return getSocialBattery() > 0 || isCloseCompanion(other);
    }

    // ----- Tiredness -----
    /** NIGHT_TIRED: home at night; TIRED: home when off duty; EXHAUSTED: home even from work; COLLAPSED: sleeps where they stand. */
    public Tiredness getTiredness() {
        return switch (Integer.valueOf(energy)) {
            case Integer e when e < 100           -> Tiredness.COLLAPSED;
            case Integer e when e < 100 + age * 2 -> Tiredness.EXHAUSTED;
            case Integer e when e < 200 + age * 2 -> Tiredness.TIRED;
            case Integer e when e < 400 + age * 2 -> Tiredness.NIGHT_TIRED;
            default                               -> Tiredness.RESTED;
        };
    }

    private RelationshipSet relationships;

    // Generic topics (docs/TOPICS_SYSTEM.md). Kept here beside relationships because interactions only
    // hold the two Colonists; the Utopian's own code reaches them through ColonistMemory.getTopics().
    private TopicMemory topics; // set in each constructor, once the id is known
    public TopicMemory getTopics() { return topics; }

    private PersonalityFactory personalityFactory;

    private int favourability;

    private int tendcount = 0;

    private char sex;

    private Personality personality;
    private boolean isMarried;

    private char sexuality;

    private boolean taken;
    private Colony colony;
    private static final AtomicInteger ID_GENERATOR = new AtomicInteger(0);

    private Pregnancy pregnancy;
    // Set from the Swing thread (move in/out) and the clock thread, read by colonist groups
    private volatile Dwelling dwelling = null;
    protected int postpartumTimer = 0;

    // ----- Composition: profession object -----

    private Colonist partner;

    private int hunger =0;
    private volatile boolean asleep = false; // mirrors ColonistStatus, for the hunger cap

    // Every energyPerHunger energy spent adds hungerPerStep hunger (energySpent carries the remainder)
    private int energyPerHunger = 5;
    private int hungerPerStep = 1;
    private int energySpent = 0;

    // How they feel (docs/MOOD_SYSTEM.md). Kept here, like topics, because interactions only hold the two Colonists.
    private final Mood mood = new Mood();

    private final EffectsManager effects = new EffectsManager();

    private Inventory inv = new Inventory(100);

    // ----- Money -----
    private final Wallet wallet = new Wallet();
    // Hours worked without pay, net: +1 per unpaid hour, -1 per paid hour, never reset (survives quitting and rehiring)
    private int unpaidHours = 0;

    /** How this Utopian stands toward their work. Only WORKING for now; striking comes later. */
    public enum WorkStance { WORKING, STRIKING }

    public Wallet getWallet() { return wallet; }

    // ----- Skills -----
    private final SkillSet skills = new SkillSet();

    /** How good they are at building, smelting and crafting. */
    public SkillSet getSkills() { return skills; }
    public WorkStance getWorkStance() { return WorkStance.WORKING; }

    // Changed by Payroll on the clock thread before colonists tick; read on the colonist's own thread
    public synchronized int getUnpaidHours() { return unpaidHours; }
    public void recordUnpaidHour() {
        synchronized (this) { unpaidHours++; }
        experience(new WorkExperience.WorkedHour(false));
    }
    public void recordPaidHour() {
        synchronized (this) { unpaidHours = Math.max(0, unpaidHours - 1); }
        experience(new WorkExperience.WorkedHour(true));
    }

    /** Where {@link #experience} sends things: their ActionManager's bus. Null until they have one. */
    private volatile Consumer<Experience> experienceSink;
    public void setExperienceSink(Consumer<Experience> sink) { this.experienceSink = sink; }

    /**
     * Something happened to them, for code that only holds the Colonist (payroll, effects, interactions, homes).
     * Safe from any thread: handled at the start of their next tick, as {@code ActionManager.experience}. Does nothing
     * for a Colonist who isn't in the world yet.
     */
    public void experience(Experience experience) {
        Consumer<Experience> sink = experienceSink;
        if (sink != null) sink.accept(experience);
    }

    /** Gone unpaid too long: quits at the end of their shift. */
    public boolean wantsToQuit() {
        return assignedBuilding != null && getUnpaidHours() > Payroll.QUIT_AFTER_UNPAID_HOURS;
    }





    public Colonist(Colony colony, String name, Profession profession, int age, int energy, int baseProductivity, char sex, Personality personality) {
        this.name = name;
        setProfession(profession);
        this.age = age;
        this.ageMonths = 0;
        this.energy = energy;
        this.baseProductivity = baseProductivity;
        this.hp = 100;
        this.children = new ArrayList<>();
        this.relationships = new RelationshipSet(this);
        this.status = "Where am I?";
        this.sex = sex;
        this.sexuality ='S';
        this.personality = personality;
        this.favourability = 0;
        this.taken = false;
        this.colony = colony;
        this.isMarried = false;
        Random id = new Random();
        this.id = ID_GENERATOR.incrementAndGet();
        this.topics = new TopicMemory(this.id);
        this.socialBattery = getMaxSocialBattery();
    }
    public Colonist(Colony colony,String name,char sex) {
        this.name = name;
        setProfession(ProfessionRegistry.get("Unemployed"));
        this.age = 0;
        this.ageMonths = 0;
        this.energy = 1;
        this.baseProductivity = 1;
        this.hp = 100;
        this.children = new ArrayList<>();
        this.relationships = new RelationshipSet(this);
        this.status = " ";
        this.sex = sex;
        personalityFactory = new PersonalityFactory();
        this.personality = personalityFactory.randomPersonality();
        this.taken = false;
        this.colony = colony;
        this.isMarried = false;
        Random id = new Random();
        this.id = ID_GENERATOR.incrementAndGet();
        this.topics = new TopicMemory(this.id);
        this.socialBattery = getMaxSocialBattery();
    }

    // ----- Basic getters and setters -----
    public String getName() { return name; }

    public int getHunger(){return hunger;}

    /** PECKISH: eat food they carry; HUNGRY: order in a restaurant; FAMISHED: go looking for food. */
    public HungerLevel getHungerLevel() {
        return switch (Integer.valueOf(hunger)) {
            case Integer h when h > 50 -> HungerLevel.FAMISHED;
            case Integer h when h > 30 -> HungerLevel.HUNGRY;
            case Integer h when h > 10 -> HungerLevel.PECKISH;
            default                    -> HungerLevel.FED;
        };
    }

    public Mood getMood() { return mood; }

    public EffectsManager getEffects() { return effects; }

    public int getEnergy() { return energy; }

    public void addtendcount(){
        tendcount++;
    }

    public int getTendcount(){
        return tendcount;
    }
    public void setEnergy(int energy) { this.energy = Math.max(0, Math.min(energy, 100)); }
    public int getAge() { return age; }

    public int getAgeMonths() { return ageMonths; }
    public int getHealth() { return hp; }
    public Personality getPersonality(){return personality;}
    public Profession getProfession;
    public int getFavourability(){return favourability;}
    public void modFavourability(int change){ favourability += change;}

    public boolean getTaken(){return taken;}

    public void setTaken(Boolean taken){this.taken = taken;}
    public void togglesexuality(char sexuality){
        this.sexuality = sexuality;
    }
    public char getSex(){
        return sex;
    }
    public char  getSexuality(){
        return sexuality;
    }
    public RelationshipSet getRelationships() { return relationships; }

    /** Only for {@link Dwelling}, which keeps its resident list in step: use {@code addResident} / {@link #moveOut}. */
    public void setDwelling(Dwelling dwelling){
        this.dwelling = dwelling;
    }

    /** Leaves their home, if they have one. */
    public void moveOut() {
        Dwelling home = dwelling;
        if (home != null) home.removeResident(this);
    }

    public void setParents(Colonist mom, Colonist dad) {
        this.bioMother = mom;
        this.bioFather = dad;
        Relationship maternal = new Relationship(this,bioMother,"Mother");
        maternal.adjustValue(RelationshipType.FAMILIAL,10);
        Relationship paternal = new Relationship(this,bioFather,"Father");
        paternal.adjustValue(RelationshipType.FAMILIAL,10);
        this.relationships.addRelationship(maternal);
        this.relationships.addRelationship(paternal);
        Relationship child1 = new Relationship(bioFather,this,"Child");
        Relationship child2 = new Relationship(bioMother,this,"Child");
        bioFather.getRelationships().addRelationship(child1);
        bioMother.getRelationships().addRelationship(child2);
        bioMother.children.add(this);
        bioFather.children.add(this);

    }

    public boolean isAlive() { return hp > 0; }

    public void takeDamage(int dmg) {
        hp -= dmg;
        if (hp < 0) hp = 0;
    }
    public int getPostpartumTimer(){
        return postpartumTimer;
    }



    public int getFoodConsumption() {
        return energy; // or you can tweak this later
    }

    public void feedExtra(int extraFood) {
        int energyGain = extraFood;
        setEnergy(energy + energyGain);
    }

    public EmployingBuilding getAssignedBuilding() { return assignedBuilding; }




    public void assignBuilding(EmployingBuilding building) {
        if (building.hasVacancy()) {
            building.addColonist(this);
            this.assignedBuilding = building;
        }
    }

    public void unassignBuilding() {
        if (assignedBuilding != null) {
            assignedBuilding.removeColonist(this);
            assignedBuilding = null;
        }
    }
    public Dwelling getDwelling() { return dwelling; }

    public void age() {
        ageMonths += 1;
        if (ageMonths == 12) {
            ageMonths = 0;
            age += 1;
        }
        if(age > 80){
            hp -= 1;
        }

        if (postpartumTimer > 0) {
            postpartumTimer--;
        }
    }
    public void setPregnancy(Pregnancy pregnancy){
        this.pregnancy = pregnancy;
    }




    public String getOccupation() {
        return getProfession() != null ? getProfession() .getName() : "Unassigned";
    }



    // ----- Children and family -----
    public ArrayList<Colonist> getChildren() { return children; }
    public Colonist getBioFather() { return bioFather; }
    public Colonist getBioMother() { return bioMother; }

    // ----- Status -----
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return name + " (" + getOccupation() + ")";
    }

    /** This colonist's own weekly timetable; edit it to change just their hours. */
    public WorkSchedule getSchedule() { return schedule; }
    public void setSchedule(WorkSchedule schedule) { this.schedule = schedule; }

    public Profession getProfession() {
        return  career.getCurrentProf();
    }

    public ColonistCareer getCareer() {
        return career;
    }

    public Job getJob() {
        return  career.getActiveJob();
    }

    public void setProfession(Profession profession) {

        career.setCurrentProf(profession);
        schedule = profession.defaultSchedule();

        if (this.getAssignedBuilding() != null &&
                !this.getAssignedBuilding().canAssign(this)) {
           this.unassignBuilding();
        }
    }

    public Colonist getBiofather() {
        return bioFather;
    }
    public Colonist getBiomother() {
        return bioMother;
    }

    public boolean isAttractedTo(Colonist c2) {
        switch (this.getSexuality()) {
            case 'S':
                return this.getSex() != c2.getSex();
            case 'G':
                return this.getSex() == c2.getSex();
            case 'B':
                return true;
            default:
                return false;
        }
    }


    public Colony getColony() {
        return colony;
    }

    public Pregnancy getPregnancy() {
        return pregnancy;
    }

    public boolean isMarried() {

        return isMarried;
    }
    public boolean isSibling(Colonist other) {
        if (other == null || other == this) return false;


        if (this.bioMother != null && this.bioMother == other.bioMother)
            return true;


        if (this.bioFather != null && this.bioFather == other.bioFather)
            return true;


        return false;
    }
    public boolean isRelated(Colonist other) {
        if (other == null || other == this) return false;


        boolean sharedMother = this.bioMother != null && this.bioMother == other.bioMother;
        boolean sharedFather = this.bioFather != null && this.bioFather == other.bioFather;

        if (sharedMother || sharedFather) return true;


        if (this.children.contains(other) || other.children.contains(this)) return true;


        return false;
    }


    public boolean isEngagedTo(Colonist c2) {
        return (this.partner == c2);
    }

    public void setEngagedTo(Colonist c2) {
        this.partner = c2;
    }

    public int getId() {
        return id;
    }

    public String getProfessionName() {
        return getProfession.getName();
    }

    public String getAssignedBuildingName() {
        if(assignedBuilding != null){
            return assignedBuilding.getName();
        }
        return "None";
    }


    /**
     * How many items a miner takes off a mine tile with each MineAction.
     * Basic miners take 1; skills and tools will raise this later.
     */
    public int getMiningAbility() {
        return 1;
    }

    public int getProductivity() {
        return baseProductivity + energy/200;
    }

    public void modEnergy(int num) {
        if (num < 0) {
            energySpent -= num;
            modHunger(energySpent / energyPerHunger * hungerPerStep);
            energySpent %= energyPerHunger;
        }
        int newen = energy + num;
        if(newen<1000){
            energy = newen;
        }
        else{
            energy = 1000;
        }
    }

    public void modHunger(int num){
        // Hard block: nothing makes a sleeping Utopian famished (over 50)
        if (asleep && num > 0) num = Math.min(num, Math.max(0, 50 - hunger));
        hunger = Math.clamp(hunger + num, 0, 100);
    }

    public void setAsleep(boolean asleep) { this.asleep = asleep; }

    /** Chance of a tick of work coming to nothing when utterly miserable. TODO author: placeholder */
    public static final double WORST_SLACK = 0.20;
    /** Chance of a tick of work counting double when delighted. TODO author: placeholder */
    public static final double BEST_SPURT = 0.10;

    /**
     * How much a tick of work comes to in this mood: usually 1; 0 now and then when low, 2 now and then when happy.
     * For work done tick by tick (building, crafting, chopping, mining).
     */
    public int workUnits(RandomGenerator rng) {
        double feeling = (mood.overall() - Mood.NEUTRAL) / (double) Mood.NEUTRAL; // -1..1
        if (feeling < 0) return rng.nextDouble() < -feeling * WORST_SLACK ? 0 : 1;
        return rng.nextDouble() < feeling * BEST_SPURT ? 2 : 1;
    }

    public int getEffort() {
        return 15*baseProductivity + (age/20) - (energy/100);
    }

    public Inventory getInventory() {
        return inv;
    }



}

