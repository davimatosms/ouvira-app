package app.ouvira.api.repository;

import app.ouvira.api.model.Meeting;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {

    Optional<Meeting> findByIdAndOwnerId(Long id, Long ownerId);

    /** Chave interna pelo id público (#161). */
    @Query("select m.id from Meeting m where m.publicId = :publicId")
    Optional<Long> findIdByPublicId(@Param("publicId") java.util.UUID publicId);

    /**
     * Padrão de busca para {@code :p}: o texto vira letras ({@code %}, {@code _} e {@code !} escapados com {@code !})
     * entre dois {@code %}. Texto vazio vira {@code %%}, que acha tudo (#244).
     */
    static String contains(String q) {
        String t = q == null ? "" : q.trim();
        return "%" + t.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    /**
     * {@code p} vem de {@link #contains} e vale para o título, o resumo, as decisões, as tarefas e a transcrição (#244);
     * {@code status} vazio = sem filtro.
     */
    @Query("""
            select m from Meeting m
            where m.ownerId = :ownerId
              and (lower(coalesce(m.title, '')) like lower(:p) escape '!'
                   or exists (select 1 from Summary su where su.meetingId = m.id
                              and (lower(su.summaryMd) like lower(:p) escape '!'
                                   or lower(cast(su.decisions as String)) like lower(:p) escape '!'))
                   or exists (select 1 from Task tk where tk.meetingId = m.id
                              and lower(tk.description) like lower(:p) escape '!')
                   or exists (select 1 from Segment sg where sg.meetingId = m.id
                              and lower(sg.text) like lower(:p) escape '!'))
              and (:status = '' or m.status = :status)
            order by m.createdAt desc, m.id desc
            """)
    List<Meeting> search(@Param("ownerId") Long ownerId, @Param("p") String p, @Param("status") String status);

    /**
     * Como {@link #search}, mas só as reuniões depois do cursor ({@code beforeAt}, {@code beforeId}) na mesma ordem (#186).
     * Sem cursor, quem chama passa uma data bem no futuro e {@code Long.MAX_VALUE}.
     */
    @Query("""
            select m from Meeting m
            where m.ownerId = :ownerId
              and (lower(coalesce(m.title, '')) like lower(:p) escape '!'
                   or exists (select 1 from Summary su where su.meetingId = m.id
                              and (lower(su.summaryMd) like lower(:p) escape '!'
                                   or lower(cast(su.decisions as String)) like lower(:p) escape '!'))
                   or exists (select 1 from Task tk where tk.meetingId = m.id
                              and lower(tk.description) like lower(:p) escape '!')
                   or exists (select 1 from Segment sg where sg.meetingId = m.id
                              and lower(sg.text) like lower(:p) escape '!'))
              and (:status = '' or m.status = :status)
              and (m.createdAt < :beforeAt or (m.createdAt = :beforeAt and m.id < :beforeId))
            order by m.createdAt desc, m.id desc
            """)
    List<Meeting> searchPage(@Param("ownerId") Long ownerId, @Param("p") String p, @Param("status") String status,
                             @Param("beforeAt") OffsetDateTime beforeAt, @Param("beforeId") Long beforeId, Pageable page);

    Optional<Meeting> findByPublicIdAndOwnerId(java.util.UUID publicId, Long ownerId);

    /** Reuniões com áudio guardado cujo prazo já passou. */
    List<Meeting> findByAudioPathIsNotNullAndAudioExpiresAtBefore(OffsetDateTime cutoff);

    List<Meeting> findByOwnerIdAndAudioPathIsNotNull(Long ownerId);

    List<Meeting> findByOwnerId(Long ownerId);
    /** Reuniões prontas criadas na janela, de todos os usuários (resumo da semana). */
    @Query("""
            select m from Meeting m
            where m.status = 'DONE' and m.createdAt >= :from and m.createdAt < :to
            order by m.ownerId, m.createdAt, m.id
            """)
    List<Meeting> findDoneBetween(@Param("from") java.time.OffsetDateTime from, @Param("to") java.time.OffsetDateTime to);

    /** Reunião de outra pessoa que foi compartilhada com uma equipe da qual {@code userId} faz parte (só leitura). */
    @Query("""
            select m from Meeting m
            where m.id = :id
              and exists (select 1 from MeetingTeam mt, TeamMember tm
                          where mt.meetingId = m.id and tm.teamId = mt.teamId and tm.userId = :userId)
            """)
    Optional<Meeting> findSharedWithMember(@Param("id") Long id, @Param("userId") Long userId);

    /** Reuniões compartilhadas com a equipe; {@code p} e {@code status} como em {@link #search}. */
    @Query("""
            select m from Meeting m
            where m.id in (select mt.meetingId from MeetingTeam mt where mt.teamId = :teamId)
              and (lower(coalesce(m.title, '')) like lower(:p) escape '!'
                   or exists (select 1 from Summary su where su.meetingId = m.id
                              and (lower(su.summaryMd) like lower(:p) escape '!'
                                   or lower(cast(su.decisions as String)) like lower(:p) escape '!'))
                   or exists (select 1 from Task tk where tk.meetingId = m.id
                              and lower(tk.description) like lower(:p) escape '!')
                   or exists (select 1 from Segment sg where sg.meetingId = m.id
                              and lower(sg.text) like lower(:p) escape '!'))
              and (:status = '' or m.status = :status)
            order by m.createdAt desc, m.id desc
            """)
    List<Meeting> searchByTeam(@Param("teamId") Long teamId, @Param("p") String p, @Param("status") String status);

    List<Meeting> findTop10ByOwnerIdAndStatusOrderByCreatedAtDescIdDesc(Long ownerId, String status);

    List<Meeting> findByOwnerIdAndStatusAndCreatedAtGreaterThanEqual(Long ownerId, String status, java.time.OffsetDateTime from);

    @Transactional
    @Modifying
    @Query("update Meeting m set m.step = :step, m.progress = :progress where m.id = :id")
    void updateProgress(@Param("id") Long id, @Param("step") String step, @Param("progress") int progress);

    /** Reuniões legíveis por {@code userId} (as dele e as compartilhadas com as equipes dele), com filtros; {@code p} como em {@link #search}, {@code status} vazio = sem filtro. */
    @Query("""
            select m from Meeting m
            where (m.ownerId = :userId
                   or exists (select 1 from MeetingTeam mt, TeamMember tm
                              where mt.meetingId = m.id and tm.teamId = mt.teamId and tm.userId = :userId))
              and (lower(coalesce(m.title, '')) like lower(:p) escape '!'
                   or exists (select 1 from Summary su where su.meetingId = m.id
                              and (lower(su.summaryMd) like lower(:p) escape '!'
                                   or lower(cast(su.decisions as String)) like lower(:p) escape '!'))
                   or exists (select 1 from Task tk where tk.meetingId = m.id
                              and lower(tk.description) like lower(:p) escape '!')
                   or exists (select 1 from Segment sg where sg.meetingId = m.id
                              and lower(sg.text) like lower(:p) escape '!'))
              and (:status = '' or m.status = :status)
              and m.createdAt >= :from and m.createdAt < :to
            order by m.createdAt desc, m.id desc
            """)
    List<Meeting> searchReadable(@Param("userId") Long userId, @Param("p") String p, @Param("status") String status,
                                 @Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to, Pageable page);
}
