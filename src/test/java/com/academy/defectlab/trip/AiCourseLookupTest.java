package com.academy.defectlab.trip;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AiCourseLookupTest {
    private final PlaceRepository places = mock(PlaceRepository.class);

    private List<PlaceView> recommend(List<Long> ids) {
        return new AiCourseService(request -> ids, places).recommend("부산 여행");
    }

    private Place place(long id, String name) {
        Place place = mock(Place.class);
        when(place.getId()).thenReturn(id);
        when(place.getName()).thenReturn(name);
        when(places.getReferenceById(id)).thenReturn(place);
        return place;
    }

    @Test
    void emptyRecommendationSkipsLookup() {
        assertThat(recommend(List.of())).isEmpty();
        verifyNoInteractions(places);
    }

    @Test
    void multiplePlacesUseOneRepositoryLookup() {
        List<Long> ids = List.of(7L, 3L);
        List<Place> found = List.of(place(7, "해운대"), place(3, "광안리"));
        when(places.findAllById(ids)).thenReturn(found);

        assertThat(recommend(ids)).hasSize(2);
        verify(places).findAllById(ids);
        verifyNoMoreInteractions(places);
    }

    @Test
    void databaseOrderDoesNotChangeRecommendedRoute() {
        List<Long> ids = List.of(7L, 3L, 7L);
        List<Place> found = List.of(place(3, "광안리"), place(7, "해운대"));
        when(places.findAllById(ids)).thenReturn(found);

        assertThat(recommend(ids)).extracting(PlaceView::name)
                .containsExactly("해운대", "광안리", "해운대");
    }

    @Test
    void missingPlaceIsSkippedWithoutChangingRemainingRoute() {
        List<Long> ids = List.of(7L, 99L, 3L, 7L);
        List<Place> found = List.of(place(3, "광안리"), place(7, "해운대"));
        when(places.findAllById(ids)).thenReturn(found);

        assertThat(recommend(ids)).extracting(PlaceView::name)
                .containsExactly("해운대", "광안리", "해운대");
        verify(places).findAllById(ids);
        verifyNoMoreInteractions(places);
    }

    @Test
    void noMatchingPlacesReturnsEmptyRouteAfterOneLookup() {
        List<Long> ids = List.of(98L, 99L);
        when(places.findAllById(ids)).thenReturn(List.of());

        assertThat(recommend(ids)).isEmpty();
        verify(places).findAllById(ids);
        verifyNoMoreInteractions(places);
    }
}
