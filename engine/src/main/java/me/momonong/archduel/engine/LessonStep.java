package me.momonong.archduel.engine;

/** The diagram and its answer use the same scenario. A scene owns the units in data. */
public final class LessonStep {
    public final String title, body, question, hint, explanation;
    public final String[] choices;
    public final int correct, scene;
    public final int[] data;

    public LessonStep(String title, String body, String question, String[] choices, int correct,
                      String hint, String explanation, int scene, int... data) {
        if (choices.length != 3 || correct < 0 || correct >= choices.length) throw new IllegalArgumentException();
        this.title = title;
        this.body = body;
        this.question = question;
        this.choices = choices.clone();
        this.correct = correct;
        this.hint = hint;
        this.explanation = explanation;
        this.scene = scene;
        this.data = data.clone();
    }

    LessonStep rotate(int by) {
        String[] reordered = new String[3];
        for (int i = 0; i < 3; i++) reordered[(i + by) % 3] = choices[i];
        return new LessonStep(title, body, question, reordered, (correct + by) % 3, hint, explanation, scene, data);
    }
}
