package app.ouvira.api.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Reunião da agenda com o estado do robô. {@code autoJoin} é a escolha feita neste evento (null = vale a regra);
 * {@code willJoin} é o resultado final. {@code botStatus} é o status da sessão (AGENDADO, ENTRANDO, ...), null sem sessão.
 * {@code botInvited}: o robô está entre os convidados; null quando não dá para pôr o robô no convite deste evento (#472).
 * {@code seriesId}: igual em todas as datas de uma reunião que se repete, null quando é avulsa (#422).
 * {@code seriesAutoJoin}: escolha feita para a série (null = sem escolha). A da data ({@code autoJoin}) vence a da série.
 */
public record CalendarEventResponse(UUID id, String provider, String title, OffsetDateTime startsAt, OffsetDateTime endsAt,
                                    String platform, String platformLabel, String meetingUrl, boolean organizerSelf,
                                    boolean externalGuests, int attendeeCount, Boolean autoJoin, boolean willJoin,
                                    boolean supported, UUID sessionId, String botStatus, String botDetail, UUID meetingId,
                                    Boolean botInvited, String seriesId, Boolean seriesAutoJoin) {}
