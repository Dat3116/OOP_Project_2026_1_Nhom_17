package audio;

import game.AudioSettings;
import game.GameState;
import java.lang.reflect.Field;
import java.util.Arrays;

public final class DynamicMusicCheck {
    public static void main(String[] args) throws Exception {
        int[] phases={0,0,1,1,1,2,2,2};
        for(int i=0;i<phases.length;i++) assert GameAudio.phaseForWave(i+1)==phases[i];
        SoundBank bank=new SoundBank();
        assert bank.menu.length==857991;
        assert bank.battle[0].length==4109296&&bank.battle[1].length==3210936&&bank.battle[2].length==888711;
        assert !Arrays.equals(bank.battle[0],bank.battle[1]);
        for(var cue:GameAudio.Cue.values()) assert bank.effect(cue).length>0;

        GameAudio audio=new GameAudio(new AudioSettings());
        Field scene=field(GameAudio.class,"scene"),music=field(GameAudio.class,"battleMusic");
        assertScene(audio,scene,GameState.MAIN_MENU,false,"MENU");
        assertScene(audio,scene,GameState.SETTINGS,false,"MENU");
        assertScene(audio,scene,GameState.PLAYING,true,"BATTLE");
        assertScene(audio,scene,GameState.VICTORY,true,"RESULT");
        assertScene(audio,scene,GameState.GAME_OVER,true,"RESULT");
        assertScene(audio,scene,GameState.PAUSED,true,"SILENT");
        assertScene(audio,scene,GameState.SETTINGS,true,"SILENT");

        Class<?> mixerType=Class.forName("audio.GameAudio$Mixer");
        var constructor=mixerType.getDeclaredConstructor(SoundBank.class);
        constructor.setAccessible(true);
        Object mixer=constructor.newInstance(bank);
        var fill=mixerType.getDeclaredMethod("fill",byte[].class,scene.getType(),music.getType(),double.class,double.class);
        fill.setAccessible(true);
        int[] frames=(int[])field(mixerType,"battleFrame").get(mixer);
        double[] gains=(double[])field(mixerType,"battleGain").get(mixer);
        var buffer=new byte[960];
        audio.startBattleMusic();
        audio.showScene(GameState.PLAYING,true);
        for(int i=0;i<20;i++) fill.invoke(mixer,buffer,scene.get(audio),music.get(audio),1d,1d);
        assert frames[0]==9600&&gains[0]>.97&&frames[1]==0;
        audio.setBattleWave(3);
        fill.invoke(mixer,buffer,scene.get(audio),music.get(audio),1d,1d);
        assert gains[0]>.5&&gains[0]<1&&gains[1]>0&&gains[1]<.5;
        int paused=frames[1];
        audio.showScene(GameState.PAUSED,true);
        fill.invoke(mixer,buffer,scene.get(audio),music.get(audio),1d,1d);
        assert frames[1]==paused&&Arrays.equals(buffer,new byte[buffer.length]);
        audio.showScene(GameState.PLAYING,true);
        fill.invoke(mixer,buffer,scene.get(audio),music.get(audio),1d,1d);
        assert frames[1]==paused+480;
        audio.startBattleMusic();
        fill.invoke(mixer,buffer,scene.get(audio),music.get(audio),1d,1d);
        assert Arrays.equals(frames,new int[]{480,0,0});
        System.out.println("Music: four packaged WAVs, phase boundaries, scene routing, crossfade, pause and replay passed.");
    }

    private static Field field(Class<?> type,String name) throws Exception {
        Field field=type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void assertScene(GameAudio audio,Field scene,GameState state,boolean map,String expected) throws Exception {
        audio.showScene(state,map);
        assert scene.get(audio).toString().equals(expected):state;
    }
}
