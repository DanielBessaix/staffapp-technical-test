package com.staffapp.housekeeping.room;

import com.staffapp.housekeeping.web.ResourceNotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RoomService {

    private final RoomRepository roomRepository;

    public RoomService(RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    /**
     * Lists the rooms of an establishment, ordered by number.
     */
    @Transactional(readOnly = true)
    public List<RoomResponse> findByEstablishment(Long establishmentId) {
        return roomRepository.findByEstablishmentIdOrderByNumber(establishmentId).stream()
                .map(RoomResponse::from)
                .toList();
    }

    /**
     * Returns a room of an establishment by id; a room of another establishment is reported as not found.
     */
    @Transactional(readOnly = true)
    public RoomResponse findById(Long id, Long establishmentId) {
        return roomRepository.findByIdAndEstablishmentId(id, establishmentId)
                .map(RoomResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + id));
    }
}
