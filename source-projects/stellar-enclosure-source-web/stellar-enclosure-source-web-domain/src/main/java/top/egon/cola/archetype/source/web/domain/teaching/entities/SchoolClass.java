package top.egon.cola.archetype.source.web.domain.teaching.entities;

import top.egon.cola.archetype.source.web.domain.teaching.enums.SchoolClassStatus;
import top.egon.cola.archetype.source.web.domain.teaching.vos.GradeCode;
import top.egon.cola.archetype.source.web.domain.teaching.vos.SchoolClassId;
import top.egon.cola.archetype.source.web.domain.user.vos.UserId;

import java.util.ArrayList;
import java.util.List;

public final class SchoolClass {
    private final SchoolClassId id;
    private final String name;
    private final Long gradeId;
    private final GradeCode gradeCode;
    private final String gradeName;
    private final SchoolClassStatus status;
    private final List<UserId> userIds;

    public SchoolClass(SchoolClassId id, String name, Long gradeId, GradeCode gradeCode,
            String gradeName, SchoolClassStatus status, List<UserId> userIds) {
        this.id = id;
        this.name = name == null ? "" : name.trim();
        this.gradeId = gradeId;
        this.gradeCode = gradeCode;
        this.gradeName = gradeName == null ? "" : gradeName.trim();
        this.status = status;
        this.userIds = new ArrayList<>(userIds);
    }

    public SchoolClassId id() { return id; }
    public String name() { return name; }
    public Long gradeId() { return gradeId; }
    public GradeCode gradeCode() { return gradeCode; }
    public String gradeName() { return gradeName; }
    public SchoolClassStatus status() { return status; }
    public List<UserId> userIds() { return List.copyOf(userIds); }

    public void assignUser(UserId userId) { userIds.add(userId); }
    public boolean hasUser(UserId userId) { return userIds.contains(userId); }

    public String getId() { return Long.toString(id.value()); }
    public String getName() { return name; }
    public String getGradeName() { return gradeName; }
    public List<String> getUserIds() { return userIds.stream().map(id -> Long.toString(id.value())).toList(); }
}
